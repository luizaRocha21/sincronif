package br.com.ifba.classroom.service;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.classroom.entity.ClassroomAtividade;
import br.com.ifba.classroom.entity.ClassroomTurma;
import br.com.ifba.classroom.repository.ClassroomAtividadeRepository;
import br.com.ifba.classroom.repository.ClassroomTurmaRepository;
import br.com.ifba.client.GoogleClassroomWebClient;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.TipoMaterialClassroomEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.material.entity.MaterialClassroom;
import br.com.ifba.material.repository.MaterialClassroomRepository;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementação do serviço de integração individual com o Google Classroom, responsável por
 * sincronizar turmas ativas, atividades, submissões do estudante e materiais de apoio com
 * upsert idempotente isolado por usuário autenticado, além de sincronização coerente por
 * matrículas ativas ({@code CURSANDO}) para contas em modo demonstração/sem OAuth externo (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class GoogleClassroomService implements GoogleClassroomIService {

    private static final ZoneId ZONA_BAHIA = ZoneId.of("America/Bahia");
    private static final String TIPO_ATIVIDADE_PADRAO = "ASSIGNMENT";
    private static final String TIPO_MATERIAL = "MATERIAL";
    private static final String PREFIXO_MATERIAL_ID = "MATERIAL_";
    private static final String PREFIXO_OFERTA_SYNC_ID = "SYNC-OFERTA-";
    private static final String PREFIXO_ATIVIDADE_SYNC_ID = "SYNC-MAT-";
    private static final String ESTADO_TURMA_PADRAO = "ACTIVE";
    private static final Set<String> STATUS_PERMITIDOS = Set.of(
            GoogleClassroomWebClient.STATUS_PENDENTE,
            GoogleClassroomWebClient.STATUS_ENTREGUE,
            TIPO_MATERIAL
    );

    private static final int MAX_COURSE_ID = 120;
    private static final int MAX_COURSEWORK_ID = 140;
    private static final int MAX_NOME_TITULO = 255;
    private static final int MAX_SECAO = 255;
    private static final int MAX_SALA = 160;
    private static final int MAX_ESTADO = 40;
    private static final int MAX_TIPO = 60;

    private final GoogleClassroomWebClient googleClassroomWebClient;
    private final ClassroomTurmaRepository classroomTurmaRepository;
    private final ClassroomAtividadeRepository classroomAtividadeRepository;
    private final AuditoriaLogIService auditoriaLogService;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final MatriculaRepository matriculaRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final DisciplinaRepository disciplinaRepository;
    private final MaterialClassroomRepository materialClassroomRepository;

    @Override
    @Transactional
    public ResultadoSincronizacao sincronizar(Long usuarioAutenticadoId, String accessToken) {
        validarUsuarioId(usuarioAutenticadoId);

        OffsetDateTime agora = OffsetDateTime.now(ZONA_BAHIA);
        log.info("Iniciando sincronização individual do Google Classroom - usuarioId={}", usuarioAutenticadoId);

        int totalAtividadesSincronizadas;
        if (ehTokenDemonstracaoOuAusente(accessToken)) {
            totalAtividadesSincronizadas = sincronizarPorMatriculasAtivas(usuarioAutenticadoId, agora);
        } else {
            List<GoogleClassroomWebClient.CourseItem> turmasExternas =
                    googleClassroomWebClient.listarTurmasAtivas(accessToken);

            if (turmasExternas == null || turmasExternas.isEmpty()) {
                totalAtividadesSincronizadas = sincronizarPorMatriculasAtivas(usuarioAutenticadoId, agora);
            } else {
                totalAtividadesSincronizadas = sincronizarComTurmasExternas(
                        usuarioAutenticadoId, accessToken, turmasExternas, agora);
            }
        }

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                null,
                null,
                AcaoAuditoriaEnum.SINCRONIZACAO_CLASSROOM,
                "CLASSROOM_TURMAS_ATIVIDADES",
                usuarioAutenticadoId,
                null
        );

        List<TurmaComPendencias> turmasAtualizadas = listarTurmas(usuarioAutenticadoId);
        ListaAtividadesResultado atividadesAtualizadas = listarAtividades(usuarioAutenticadoId, null, null);
        long totalPendentes = turmasAtualizadas.stream()
                .mapToLong(TurmaComPendencias::atividadesPendentes)
                .sum();

        log.info("Sincronização individual do Google Classroom concluída - usuarioId={} turmas={} itensSincronizados={} pendentes={}",
                usuarioAutenticadoId, turmasAtualizadas.size(), totalAtividadesSincronizadas, totalPendentes);

        return new ResultadoSincronizacao(
                agora,
                turmasAtualizadas,
                atividadesAtualizadas.atividades(),
                atividadesAtualizadas.nomesPorTurmaId(),
                totalPendentes
        );
    }

    private int sincronizarComTurmasExternas(
            Long usuarioAutenticadoId,
            String accessToken,
            List<GoogleClassroomWebClient.CourseItem> turmasExternas,
            OffsetDateTime agora) {
        int totalAtividadesSincronizadas = 0;

        for (GoogleClassroomWebClient.CourseItem turmaExterna : turmasExternas) {
            if (turmaExterna == null || turmaExterna.googleCourseId() == null
                    || turmaExterna.googleCourseId().isBlank()) {
                continue;
            }

            ClassroomTurma turmaPersistida = upsertTurma(usuarioAutenticadoId, turmaExterna, agora);
            String courseId = turmaPersistida.getGoogleCourseId();

            List<GoogleClassroomWebClient.CourseWorkItem> atividadesExternas =
                    googleClassroomWebClient.listarAtividades(accessToken, courseId);
            List<GoogleClassroomWebClient.StudentSubmissionItem> submissoesExternas =
                    googleClassroomWebClient.listarSubmissoesAluno(accessToken, courseId);
            List<GoogleClassroomWebClient.CourseWorkMaterialItem> materiaisExternos =
                    googleClassroomWebClient.listarMateriais(accessToken, courseId);

            Map<String, String> statusPorCourseworkId = indexarStatusSubmissoes(submissoesExternas);

            for (GoogleClassroomWebClient.CourseWorkItem atividadeExterna : atividadesExternas) {
                if (atividadeExterna == null || atividadeExterna.googleCourseworkId() == null
                        || atividadeExterna.googleCourseworkId().isBlank()) {
                    continue;
                }
                String statusEntrega = statusPorCourseworkId.getOrDefault(
                        atividadeExterna.googleCourseworkId(),
                        GoogleClassroomWebClient.STATUS_PENDENTE
                );
                upsertAtividade(usuarioAutenticadoId, turmaPersistida, atividadeExterna, statusEntrega, agora);
                totalAtividadesSincronizadas++;
            }

            for (GoogleClassroomWebClient.CourseWorkMaterialItem materialExterno : materiaisExternos) {
                if (materialExterno == null || materialExterno.googleMaterialId() == null
                        || materialExterno.googleMaterialId().isBlank()) {
                    continue;
                }
                upsertMaterial(usuarioAutenticadoId, turmaPersistida, materialExterno, agora);
                totalAtividadesSincronizadas++;
            }
        }
        return totalAtividadesSincronizadas;
    }

    /**
     * Sincroniza {@code classroom_turmas} e {@code classroom_atividades} exclusivamente com base nas
     * matrículas ativas ({@code CURSANDO}) do estudante autenticado, removendo turmas/atividades
     * obsoletas de disciplinas nas quais ele não está matriculado.
     */
    private int sincronizarPorMatriculasAtivas(Long usuarioAutenticadoId, OffsetDateTime agora) {
        Optional<PerfilEstudante> perfilOpt = perfilEstudanteRepository.findByUsuarioId(usuarioAutenticadoId)
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                .filter(p -> p.getId() != null);

        List<Matricula> matriculasCursando = perfilOpt
                .map(perfil -> matriculaRepository.findByPerfilEstudanteIdAndStatus(
                        perfil.getId(), StatusMatriculaEnum.CURSANDO))
                .orElse(List.of());

        Set<Long> ofertasMatriculadasIds = matriculasCursando.stream()
                .map(Matricula::getOfertaDisciplinaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        Map<Long, OfertaDisciplina> ofertasPorId = new LinkedHashMap<>();
        if (!ofertasMatriculadasIds.isEmpty()) {
            for (OfertaDisciplina oferta : ofertaDisciplinaRepository.findAllById(ofertasMatriculadasIds)) {
                if (oferta != null && oferta.getId() != null) {
                    ofertasPorId.put(oferta.getId(), oferta);
                }
            }
        }

        Set<Long> disciplinaIds = ofertasPorId.values().stream()
                .map(OfertaDisciplina::getDisciplinaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Disciplina> disciplinasPorId = disciplinaIds.isEmpty()
                ? Map.of()
                : disciplinaRepository.findAllById(disciplinaIds).stream()
                        .filter(d -> d != null && d.getId() != null)
                        .collect(Collectors.toMap(Disciplina::getId, d -> d, (a, b) -> a));

        Set<String> courseIdsPermitidos = new LinkedHashSet<>();
        for (OfertaDisciplina oferta : ofertasPorId.values()) {
            courseIdsPermitidos.add(resolverCourseIdDaOferta(oferta));
        }

        // Remove turmas/atividades inconsistentes de disciplinas não matriculadas
        List<ClassroomTurma> turmasExistentes =
                classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(usuarioAutenticadoId);
        for (ClassroomTurma existente : turmasExistentes) {
            if (existente.getGoogleCourseId() == null
                    || !courseIdsPermitidos.contains(existente.getGoogleCourseId())) {
                List<ClassroomAtividade> atividadesObsoletas =
                        classroomAtividadeRepository.listarPorUsuarioETurmaOrdenadas(
                                usuarioAutenticadoId, existente.getId());
                if (!atividadesObsoletas.isEmpty()) {
                    classroomAtividadeRepository.deleteAll(atividadesObsoletas);
                }
                classroomTurmaRepository.delete(existente);
            }
        }

        int totalAtividadesSincronizadas = 0;

        for (OfertaDisciplina oferta : ofertasPorId.values()) {
            Disciplina disciplina = oferta.getDisciplinaId() != null
                    ? disciplinasPorId.get(oferta.getDisciplinaId())
                    : null;

            String courseId = resolverCourseIdDaOferta(oferta);
            String nomeTurma = formatarNomeTurmaOferta(disciplina, oferta);
            String descricaoTurma = (disciplina != null && disciplina.getEmenta() != null
                    && !disciplina.getEmenta().isBlank())
                    ? disciplina.getEmenta()
                    : "Turma sincronizada com base na matrícula ativa no SincronIF.";

            GoogleClassroomWebClient.CourseItem courseItem = new GoogleClassroomWebClient.CourseItem(
                    courseId,
                    nomeTurma,
                    oferta.getDiarioSuap(),
                    oferta.getSalaPadrao(),
                    descricaoTurma,
                    oferta.getClassroomLink(),
                    ESTADO_TURMA_PADRAO
            );
            ClassroomTurma turmaPersistida = upsertTurma(usuarioAutenticadoId, courseItem, agora);

            List<MaterialClassroom> materiaisOferta = materialClassroomRepository
                    .findByOfertaDisciplinaId(oferta.getId(), Pageable.unpaged())
                    .getContent();

            for (MaterialClassroom material : materiaisOferta) {
                if (material == null || material.getId() == null) {
                    continue;
                }
                boolean ehAvaliacaoOuAtividade = material.getTipoMaterial() == TipoMaterialClassroomEnum.ATIVIDADE
                        || material.getTipoMaterial() == TipoMaterialClassroomEnum.LISTA_EXERCICIO
                        || material.getDataEntregaLimite() != null;

                String courseworkId = truncarObrigatorio(
                        PREFIXO_ATIVIDADE_SYNC_ID + material.getId(),
                        MAX_COURSEWORK_ID
                );

                ClassroomAtividade entidade = classroomAtividadeRepository
                        .findByUsuarioIdAndGoogleCourseIdAndGoogleCourseworkId(
                                usuarioAutenticadoId, courseId, courseworkId)
                        .orElseGet(ClassroomAtividade::new);

                entidade.setUsuarioId(usuarioAutenticadoId);
                entidade.setTurmaId(turmaPersistida.getId());
                entidade.setGoogleCourseId(courseId);
                entidade.setGoogleCourseworkId(courseworkId);
                entidade.setTitulo(truncarComFallback(material.getTitulo(), MAX_NOME_TITULO, "Atividade da disciplina"));
                String descricaoMaterial = (material.getResumoIa() != null && !material.getResumoIa().isBlank())
                        ? material.getResumoIa()
                        : material.getConteudoExtraido();
                entidade.setDescricao(limparTextoOpcional(descricaoMaterial));
                entidade.setTipo(ehAvaliacaoOuAtividade ? TIPO_ATIVIDADE_PADRAO : TIPO_MATERIAL);
                entidade.setDataEntrega(material.getDataEntregaLimite());
                entidade.setPontuacaoMaxima(null);

                if (ehAvaliacaoOuAtividade) {
                    String statusAtual = entidade.getStatusEntrega();
                    entidade.setStatusEntrega(
                            GoogleClassroomWebClient.STATUS_ENTREGUE.equals(statusAtual)
                                    ? GoogleClassroomWebClient.STATUS_ENTREGUE
                                    : GoogleClassroomWebClient.STATUS_PENDENTE
                    );
                } else {
                    entidade.setStatusEntrega(TIPO_MATERIAL);
                }

                String link = (material.getUrlOriginal() != null && !material.getUrlOriginal().isBlank())
                        ? material.getUrlOriginal()
                        : oferta.getClassroomLink();
                entidade.setLinkClassroom(limparTextoOpcional(link));
                entidade.setAtualizadoEm(material.getAtualizadoEm() != null ? material.getAtualizadoEm() : agora);

                classroomAtividadeRepository.save(entidade);
                totalAtividadesSincronizadas++;
            }
        }

        log.info("Sincronização por matrículas ativas (modo demonstração/sem OAuth) concluída - usuarioId={} ofertas={} itens={}",
                usuarioAutenticadoId, ofertasPorId.size(), totalAtividadesSincronizadas);
        return totalAtividadesSincronizadas;
    }

    private boolean ehTokenDemonstracaoOuAusente(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            return true;
        }
        String normalizado = accessToken.trim().toUpperCase(Locale.ROOT);
        return normalizado.startsWith("DEMO")
                || normalizado.startsWith("MOCK")
                || normalizado.startsWith("SIMULADO")
                || normalizado.startsWith("OFFLINE");
    }

    private String resolverCourseIdDaOferta(OfertaDisciplina oferta) {
        if (oferta.getClassroomCourseId() != null && !oferta.getClassroomCourseId().isBlank()) {
            return truncarObrigatorio(oferta.getClassroomCourseId(), MAX_COURSE_ID);
        }
        return truncarObrigatorio(PREFIXO_OFERTA_SYNC_ID + oferta.getId(), MAX_COURSE_ID);
    }

    private String formatarNomeTurmaOferta(Disciplina disciplina, OfertaDisciplina oferta) {
        if (disciplina != null) {
            String codigo = (disciplina.getCodigo() != null && !disciplina.getCodigo().isBlank())
                    ? disciplina.getCodigo().trim()
                    : (disciplina.getSigla() != null ? disciplina.getSigla().trim() : "");
            String nome = disciplina.getNome() != null ? disciplina.getNome().trim() : "";
            if (!codigo.isEmpty() && !nome.isEmpty()) {
                return codigo + " · " + nome;
            }
            if (!nome.isEmpty()) {
                return nome;
            }
            if (!codigo.isEmpty()) {
                return codigo;
            }
        }
        return oferta.getCodigoOferta() != null && !oferta.getCodigoOferta().isBlank()
                ? oferta.getCodigoOferta()
                : "Oferta #" + oferta.getId();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TurmaComPendencias> listarTurmas(Long usuarioAutenticadoId) {
        validarUsuarioId(usuarioAutenticadoId);

        List<ClassroomTurma> turmas = classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(usuarioAutenticadoId);
        if (turmas.isEmpty()) {
            return List.of();
        }

        Map<Long, Long> pendentesPorTurma = carregarContagemPendentesPorTurma(usuarioAutenticadoId);
        List<TurmaComPendencias> resultado = new ArrayList<>(turmas.size());
        for (ClassroomTurma turma : turmas) {
            long pendentes = pendentesPorTurma.getOrDefault(turma.getId(), 0L);
            resultado.add(new TurmaComPendencias(turma, pendentes));
        }
        return resultado;
    }

    @Override
    @Transactional(readOnly = true)
    public ListaAtividadesResultado listarAtividades(Long usuarioAutenticadoId, Long turmaId, String status) {
        validarUsuarioId(usuarioAutenticadoId);

        String statusNormalizado = normalizarFiltroStatus(status);

        if (turmaId != null) {
            classroomTurmaRepository.findByIdAndUsuarioId(turmaId, usuarioAutenticadoId)
                    .orElseThrow(() -> new BusinessException(
                            "A matéria selecionada não foi encontrada na sua conta."));
        }

        List<ClassroomAtividade> atividades;
        if (turmaId != null && statusNormalizado != null) {
            atividades = classroomAtividadeRepository.listarPorUsuarioTurmaEStatusOrdenadas(
                    usuarioAutenticadoId, turmaId, statusNormalizado);
        } else if (turmaId != null) {
            atividades = classroomAtividadeRepository.listarPorUsuarioETurmaOrdenadas(
                    usuarioAutenticadoId, turmaId);
        } else if (statusNormalizado != null) {
            atividades = classroomAtividadeRepository.listarPorUsuarioEStatusOrdenadas(
                    usuarioAutenticadoId, statusNormalizado);
        } else {
            atividades = classroomAtividadeRepository.listarPorUsuarioOrdenadas(usuarioAutenticadoId);
        }

        Map<Long, String> nomesPorTurmaId = new HashMap<>();
        for (ClassroomTurma turma : classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(usuarioAutenticadoId)) {
            nomesPorTurmaId.put(turma.getId(), turma.getNome());
        }

        return new ListaAtividadesResultado(atividades, nomesPorTurmaId);
    }

    private ClassroomTurma upsertTurma(
            Long usuarioId,
            GoogleClassroomWebClient.CourseItem externa,
            OffsetDateTime agora) {
        String courseId = truncarObrigatorio(externa.googleCourseId(), MAX_COURSE_ID);

        ClassroomTurma entidade = classroomTurmaRepository
                .findByUsuarioIdAndGoogleCourseId(usuarioId, courseId)
                .orElseGet(ClassroomTurma::new);

        entidade.setUsuarioId(usuarioId);
        entidade.setGoogleCourseId(courseId);
        entidade.setNome(truncarComFallback(externa.nome(), MAX_NOME_TITULO, "Matéria sem nome"));
        entidade.setSecao(truncarOpcional(externa.secao(), MAX_SECAO));
        entidade.setSala(truncarOpcional(externa.sala(), MAX_SALA));
        entidade.setDescricao(limparTextoOpcional(externa.descricao()));
        entidade.setLinkClassroom(limparTextoOpcional(externa.linkClassroom()));
        entidade.setEstado(truncarComFallback(externa.estado(), MAX_ESTADO, ESTADO_TURMA_PADRAO));
        entidade.setSincronizadoEm(agora);

        return classroomTurmaRepository.save(entidade);
    }

    private void upsertAtividade(
            Long usuarioId,
            ClassroomTurma turma,
            GoogleClassroomWebClient.CourseWorkItem externa,
            String statusEntrega,
            OffsetDateTime agora) {
        String courseId = turma.getGoogleCourseId();
        String courseworkId = truncarObrigatorio(externa.googleCourseworkId(), MAX_COURSEWORK_ID);

        ClassroomAtividade entidade = classroomAtividadeRepository
                .findByUsuarioIdAndGoogleCourseIdAndGoogleCourseworkId(usuarioId, courseId, courseworkId)
                .orElseGet(ClassroomAtividade::new);

        entidade.setUsuarioId(usuarioId);
        entidade.setTurmaId(turma.getId());
        entidade.setGoogleCourseId(courseId);
        entidade.setGoogleCourseworkId(courseworkId);
        entidade.setTitulo(truncarComFallback(externa.titulo(), MAX_NOME_TITULO, "Atividade sem título"));
        entidade.setDescricao(limparTextoOpcional(externa.descricao()));
        entidade.setTipo(truncarComFallback(externa.tipo(), MAX_TIPO, TIPO_ATIVIDADE_PADRAO));
        entidade.setDataEntrega(externa.dataEntrega());
        entidade.setPontuacaoMaxima(externa.pontuacaoMaxima());
        entidade.setStatusEntrega(statusEntrega);
        entidade.setLinkClassroom(limparTextoOpcional(externa.linkClassroom()));
        entidade.setAtualizadoEm(externa.atualizadoEm() != null ? externa.atualizadoEm() : agora);

        classroomAtividadeRepository.save(entidade);
    }

    private void upsertMaterial(
            Long usuarioId,
            ClassroomTurma turma,
            GoogleClassroomWebClient.CourseWorkMaterialItem externo,
            OffsetDateTime agora) {
        String courseId = turma.getGoogleCourseId();
        String courseworkId = truncarObrigatorio(
                PREFIXO_MATERIAL_ID + externo.googleMaterialId().trim(),
                MAX_COURSEWORK_ID
        );

        ClassroomAtividade entidade = classroomAtividadeRepository
                .findByUsuarioIdAndGoogleCourseIdAndGoogleCourseworkId(usuarioId, courseId, courseworkId)
                .orElseGet(ClassroomAtividade::new);

        entidade.setUsuarioId(usuarioId);
        entidade.setTurmaId(turma.getId());
        entidade.setGoogleCourseId(courseId);
        entidade.setGoogleCourseworkId(courseworkId);
        entidade.setTitulo(truncarComFallback(externo.titulo(), MAX_NOME_TITULO, "Material de apoio"));
        entidade.setDescricao(limparTextoOpcional(externo.descricao()));
        entidade.setTipo(TIPO_MATERIAL);
        entidade.setDataEntrega(null);
        entidade.setPontuacaoMaxima(null);
        entidade.setStatusEntrega(TIPO_MATERIAL);
        entidade.setLinkClassroom(limparTextoOpcional(externo.linkClassroom()));
        entidade.setAtualizadoEm(externo.atualizadoEm() != null ? externo.atualizadoEm() : agora);

        classroomAtividadeRepository.save(entidade);
    }

    private Map<String, String> indexarStatusSubmissoes(
            List<GoogleClassroomWebClient.StudentSubmissionItem> submissoes) {
        Map<String, String> statusPorAtividade = new HashMap<>();
        if (submissoes == null || submissoes.isEmpty()) {
            return statusPorAtividade;
        }
        for (GoogleClassroomWebClient.StudentSubmissionItem submissao : submissoes) {
            if (submissao == null || submissao.googleCourseworkId() == null
                    || submissao.googleCourseworkId().isBlank()) {
                continue;
            }
            String chave = submissao.googleCourseworkId().trim();
            String novoStatus = submissao.statusEntrega() != null
                    ? submissao.statusEntrega()
                    : GoogleClassroomWebClient.STATUS_PENDENTE;

            // Se já houver submissão entregue para a mesma atividade, preserva ENTREGUE
            String atual = statusPorAtividade.get(chave);
            if (!GoogleClassroomWebClient.STATUS_ENTREGUE.equals(atual)) {
                statusPorAtividade.put(chave, novoStatus);
            }
        }
        return statusPorAtividade;
    }

    private Map<Long, Long> carregarContagemPendentesPorTurma(Long usuarioId) {
        Map<Long, Long> mapa = new HashMap<>();
        List<Object[]> linhas = classroomAtividadeRepository.contarPorTurmaEStatus(
                usuarioId, GoogleClassroomWebClient.STATUS_PENDENTE);
        for (Object[] linha : linhas) {
            if (linha != null && linha.length >= 2 && linha[0] instanceof Number turmaIdNum
                    && linha[1] instanceof Number totalNum) {
                mapa.put(turmaIdNum.longValue(), totalNum.longValue());
            }
        }
        return mapa;
    }

    private String normalizarFiltroStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String normalizado = status.trim().toUpperCase(Locale.ROOT);
        if (!STATUS_PERMITIDOS.contains(normalizado)) {
            throw new BusinessException("Filtro de situação inválido. Utilize PENDENTE ou ENTREGUE.");
        }
        return normalizado;
    }

    private void validarUsuarioId(Long usuarioId) {
        if (usuarioId == null) {
            throw new BusinessException("Faça login novamente para acessar suas matérias do Google Classroom.");
        }
    }

    private String truncarObrigatorio(String valor, int maxLen) {
        String limpo = valor.trim();
        return limpo.length() > maxLen ? limpo.substring(0, maxLen) : limpo;
    }

    private String truncarComFallback(String valor, int maxLen, String fallback) {
        if (valor == null || valor.isBlank()) {
            return fallback;
        }
        String limpo = valor.trim();
        return limpo.length() > maxLen ? limpo.substring(0, maxLen) : limpo;
    }

    private String truncarOpcional(String valor, int maxLen) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String limpo = valor.trim();
        return limpo.length() > maxLen ? limpo.substring(0, maxLen) : limpo;
    }

    private String limparTextoOpcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return valor.trim();
    }
}

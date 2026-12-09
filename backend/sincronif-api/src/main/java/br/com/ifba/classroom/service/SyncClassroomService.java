package br.com.ifba.classroom.service;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.classroom.dto.ItemExtensaoClassroomDto;
import br.com.ifba.classroom.dto.SyncClassroomExtensaoRequestDto;
import br.com.ifba.classroom.dto.SyncClassroomOAuthRequestDto;
import br.com.ifba.client.ClassroomAnnouncementDto;
import br.com.ifba.client.ClassroomCourseDto;
import br.com.ifba.client.ClassroomCourseWorkDto;
import br.com.ifba.client.ClassroomMaterialDto;
import br.com.ifba.client.ClassroomWebClient;
import br.com.ifba.client.GeminiWebClient;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.TipoMaterialClassroomEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.material.entity.MaterialClassroom;
import br.com.ifba.material.repository.MaterialClassroomRepository;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;
import reactor.util.function.Tuple3;

import java.net.URI;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Pattern;

/**
 * Implementação do serviço de sincronização do Google Classroom (via API OAuth com
 * {@link ClassroomWebClient} e via payload da extensão do navegador), garantindo
 * deduplicação estrita por {@code (oferta_disciplina_id, external_activity_id)} e
 * indexação vetorial (768d) uma única vez por {@code oferta_disciplina} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class SyncClassroomService implements SyncClassroomIService {

    private static final String CANAL_OAUTH = "OAUTH_API";
    private static final String CANAL_EXTENSAO = "EXTENSAO_NAVEGADOR";
    private static final int MAX_TEXTO_EMBEDDING = 8000;
    private static final int MAX_TITULO = 255;
    private static final int MAX_EXTERNAL_ID = 140;
    private static final Set<PapelUsuarioEnum> PAPEIS_ESCRITA_CLASSROOM = Set.of(
            PapelUsuarioEnum.SUPER_ADMIN,
            PapelUsuarioEnum.ADMIN_CURSO,
            PapelUsuarioEnum.DOCENTE
    );
    private static final Pattern STORAGE_BUCKET_PATH_PATTERN =
            Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._/-]{0,254}$");

    private final ConcurrentHashMap<Long, ReentrantLock> travasPorOferta = new ConcurrentHashMap<>();

    private final ClassroomWebClient classroomWebClient;
    private final GeminiWebClient geminiWebClient;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final MaterialClassroomRepository materialClassroomRepository;
    private final ScopedRbacService scopedRbacService;
    private final AuditoriaLogIService auditoriaLogService;

    @Override
    public List<ClassroomCourseDto> listarCursosOAuth(
            String googleAccessToken,
            String courseStates,
            Integer pageSize) {
        log.info("Consultando turmas do Google Classroom via OAuth API (estado={})", courseStates);
        List<ClassroomCourseDto> cursos = classroomWebClient
                .listarCursos(googleAccessToken, courseStates, pageSize)
                .block();
        return cursos != null ? cursos : List.of();
    }

    @Override
    @Transactional
    public SyncClassroomResultado sincronizarViaOAuth(
            SyncClassroomOAuthRequestDto request,
            String googleAccessToken,
            Long usuarioAutenticadoId) {
        if (request == null || request.getOfertaDisciplinaId() == null) {
            throw new BusinessException("O identificador da oferta de disciplina é obrigatório.");
        }
        if (googleAccessToken == null || googleAccessToken.isBlank()) {
            throw new BusinessException(
                    "Token OAuth do Google Classroom ausente. Envie no cabeçalho X-Google-Access-Token.");
        }

        OfertaDisciplina oferta = ofertaDisciplinaRepository.findById(request.getOfertaDisciplinaId())
                .orElseThrow(() -> new BusinessException(
                        "Oferta de disciplina não encontrada para o id: " + request.getOfertaDisciplinaId()));

        scopedRbacService.validarPapelEEscopoCurso(
                usuarioAutenticadoId, PAPEIS_ESCRITA_CLASSROOM, oferta.getCursoId());

        String classroomCourseId = resolverClassroomCourseId(
                request.getClassroomCourseId(), oferta.getClassroomCourseId());

        int pageSize = request.getPageSize() != null ? request.getPageSize() : 50;

        log.info("Iniciando sincronização Google Classroom via OAuth - ofertaId={} classroomCourseId={} usuarioId={}",
                oferta.getId(), classroomCourseId, usuarioAutenticadoId);

        Tuple3<List<ClassroomCourseWorkDto>, List<ClassroomAnnouncementDto>, List<ClassroomMaterialDto>> coletados =
                Mono.zip(
                        classroomWebClient.listarAtividades(googleAccessToken, classroomCourseId, pageSize),
                        classroomWebClient.listarAvisos(googleAccessToken, classroomCourseId, pageSize),
                        classroomWebClient.listarMateriais(googleAccessToken, classroomCourseId, pageSize)
                ).block();

        List<ItemSincronizacaoCanonico> itensCanonicos = new ArrayList<>();
        if (coletados != null) {
            for (ClassroomCourseWorkDto atividade : coletados.getT1()) {
                converterAtividade(atividade).ifPresent(itensCanonicos::add);
            }
            for (ClassroomAnnouncementDto aviso : coletados.getT2()) {
                converterAviso(aviso).ifPresent(itensCanonicos::add);
            }
            for (ClassroomMaterialDto material : coletados.getT3()) {
                converterMaterial(material).ifPresent(itensCanonicos::add);
            }
        }

        return processarLoteSincronizacao(
                oferta,
                classroomCourseId,
                CANAL_OAUTH,
                itensCanonicos,
                usuarioAutenticadoId
        );
    }

    @Override
    @Transactional
    public SyncClassroomResultado sincronizarViaExtensao(
            SyncClassroomExtensaoRequestDto request,
            Long usuarioAutenticadoId) {
        if (request == null || request.getItens() == null || request.getItens().isEmpty()) {
            throw new BusinessException("O payload da extensão deve conter ao menos um item para sincronização.");
        }

        OfertaDisciplina oferta = resolverOfertaParaExtensao(
                request.getOfertaDisciplinaId(), request.getClassroomCourseId());

        scopedRbacService.validarPapelEEscopoCurso(
                usuarioAutenticadoId, PAPEIS_ESCRITA_CLASSROOM, oferta.getCursoId());

        String classroomCourseId = (request.getClassroomCourseId() != null && !request.getClassroomCourseId().isBlank())
                ? request.getClassroomCourseId().trim()
                : oferta.getClassroomCourseId();

        log.info("Iniciando sincronização Google Classroom via Extensão - ofertaId={} itens={} usuarioId={}",
                oferta.getId(), request.getItens().size(), usuarioAutenticadoId);

        List<ItemSincronizacaoCanonico> itensCanonicos = new ArrayList<>(request.getItens().size());
        for (ItemExtensaoClassroomDto dto : request.getItens()) {
            if (dto == null || dto.getExternalActivityId() == null || dto.getExternalActivityId().isBlank()) {
                continue;
            }
            itensCanonicos.add(new ItemSincronizacaoCanonico(
                    truncar(dto.getExternalActivityId().trim(), MAX_EXTERNAL_ID),
                    dto.getTipoMaterial() != null ? dto.getTipoMaterial() : TipoMaterialClassroomEnum.MATERIAL_APOIO,
                    truncar(dto.getTitulo().trim(), MAX_TITULO),
                    dto.getConteudoExtraido().trim(),
                    limparTextoOpcional(dto.getResumoIa()),
                    sanitizarUrlOpcional(dto.getUrlOriginal()),
                    validarStorageBucketPathOpcional(dto.getStorageBucketPath()),
                    dto.getDataPublicacaoOrigem(),
                    dto.getDataEntregaLimite()
            ));
        }

        if (itensCanonicos.isEmpty()) {
            throw new BusinessException("Nenhum item válido encontrado no payload da extensão.");
        }

        return processarLoteSincronizacao(
                oferta,
                classroomCourseId,
                CANAL_EXTENSAO,
                itensCanonicos,
                usuarioAutenticadoId
        );
    }

    /**
     * Pipeline unificado de deduplicação por {@code (oferta_disciplina_id, external_activity_id)}
     * e indexação vetorial única (768d) por {@code oferta_disciplina}.
     */
    private SyncClassroomResultado processarLoteSincronizacao(
            OfertaDisciplina oferta,
            String classroomCourseId,
            String canal,
            List<ItemSincronizacaoCanonico> itens,
            Long usuarioAutenticadoId) {
        Long ofertaId = oferta.getId();
        ReentrantLock trava = travasPorOferta.computeIfAbsent(ofertaId, k -> new ReentrantLock());
        trava.lock();
        try {
            // Carrega previamente todos os external_activity_id que já possuem embedding na oferta
            Set<String> externalIdsJaIndexadosNaOferta = new HashSet<>(
                    materialClassroomRepository.findExternalActivityIdsComEmbeddingPorOferta(ofertaId));

            Set<String> chavesProcessadasNoLote = new LinkedHashSet<>();
            List<MaterialClassroom> materiaisProcessados = new ArrayList<>();
            List<String> avisos = new ArrayList<>();

            int totalNovos = 0;
            int totalDeduplicados = 0;
            int totalAtualizados = 0;
            int totalEmbeddingsIndexados = 0;
            int totalEmbeddingsReaproveitados = 0;
            int totalEmbeddingsPendentes = 0;

            for (ItemSincronizacaoCanonico item : itens) {
                String chaveNorm = item.externalActivityId().trim();
                if (!chavesProcessadasNoLote.add(chaveNorm)) {
                    totalDeduplicados++;
                    continue;
                }

                Optional<MaterialClassroom> existenteOpt = materialClassroomRepository
                        .findByOfertaDisciplinaIdAndExternalActivityId(ofertaId, chaveNorm);

                MaterialClassroom materialPersistido;
                boolean ehNovo = false;

                if (existenteOpt.isPresent()) {
                    totalDeduplicados++;
                    MaterialClassroom existente = existenteOpt.get();
                    if (atualizarCamposSeAlterados(existente, item)) {
                        materialPersistido = materialClassroomRepository.save(existente);
                        totalAtualizados++;
                    } else {
                        materialPersistido = existente;
                    }
                } else {
                    MaterialClassroom novo = new MaterialClassroom();
                    novo.setOfertaDisciplinaId(ofertaId);
                    novo.setExternalActivityId(chaveNorm);
                    novo.setTipoMaterial(item.tipoMaterial());
                    novo.setTitulo(item.titulo());
                    novo.setConteudoExtraido(item.conteudoExtraido());
                    novo.setResumoIa(item.resumoIa());
                    novo.setUrlOriginal(item.urlOriginal());
                    novo.setStorageBucketPath(item.storageBucketPath());
                    novo.setDataPublicacaoOrigem(item.dataPublicacaoOrigem());
                    novo.setDataEntregaLimite(item.dataEntregaLimite());

                    materialPersistido = materialClassroomRepository.save(novo);
                    ehNovo = true;
                    totalNovos++;
                }

                // Indexação vetorial estritamente única por (oferta_disciplina_id, external_activity_id)
                if (externalIdsJaIndexadosNaOferta.contains(chaveNorm)) {
                    materialPersistido.setEmbeddingIndexado(Boolean.TRUE);
                    totalEmbeddingsReaproveitados++;
                } else {
                    try {
                        String textoParaVetorizar = montarTextoParaEmbedding(materialPersistido);
                        List<Double> vetor = geminiWebClient
                                .embedContent(textoParaVetorizar, "RETRIEVAL_DOCUMENT")
                                .block();
                        String vetorPg = geminiWebClient.formatarPgVector(vetor);

                        int gravado = materialClassroomRepository.indexarEmbeddingSeAusente(
                                materialPersistido.getId(), vetorPg);
                        externalIdsJaIndexadosNaOferta.add(chaveNorm);
                        materialPersistido.setEmbeddingIndexado(Boolean.TRUE);

                        if (gravado > 0) {
                            totalEmbeddingsIndexados++;
                        } else {
                            totalEmbeddingsReaproveitados++;
                        }
                    } catch (Exception ex) {
                        materialPersistido.setEmbeddingIndexado(Boolean.FALSE);
                        totalEmbeddingsPendentes++;
                        log.warn("Embedding pendente para ofertaId={} externalActivityId={} (novo={}): {}",
                                ofertaId, chaveNorm, ehNovo, ex.getMessage());
                        avisos.add("Embedding pendente para '" + materialPersistido.getTitulo()
                                + "' (" + chaveNorm + "): " + ex.getMessage());
                    }
                }

                materiaisProcessados.add(materialPersistido);
            }

            auditoriaLogService.registrar(
                    usuarioAutenticadoId,
                    oferta.getCursoId(),
                    null,
                    AcaoAuditoriaEnum.SINCRONIZACAO_CLASSROOM,
                    "MATERIAIS_CLASSROOM",
                    ofertaId,
                    null
            );

            log.info("Sincronização Classroom ({}) concluída: ofertaId={} recebidos={} novos={} deduplicados={} "
                            + "atualizados={} embeddingsIndexados={} embeddingsReaproveitados={} pendentes={}",
                    canal, ofertaId, itens.size(), totalNovos, totalDeduplicados, totalAtualizados,
                    totalEmbeddingsIndexados, totalEmbeddingsReaproveitados, totalEmbeddingsPendentes);

            return new SyncClassroomResultado(
                    ofertaId,
                    classroomCourseId,
                    canal,
                    itens.size(),
                    totalNovos,
                    totalDeduplicados,
                    totalAtualizados,
                    totalEmbeddingsIndexados,
                    totalEmbeddingsReaproveitados,
                    totalEmbeddingsPendentes,
                    materiaisProcessados,
                    avisos
            );
        } finally {
            trava.unlock();
        }
    }

    private OfertaDisciplina resolverOfertaParaExtensao(Long ofertaDisciplinaId, String classroomCourseId) {
        if (ofertaDisciplinaId != null) {
            return ofertaDisciplinaRepository.findById(ofertaDisciplinaId)
                    .orElseThrow(() -> new BusinessException(
                            "Oferta de disciplina não encontrada para o id: " + ofertaDisciplinaId));
        }
        if (classroomCourseId != null && !classroomCourseId.isBlank()) {
            return ofertaDisciplinaRepository.findByClassroomCourseId(classroomCourseId.trim())
                    .orElseThrow(() -> new BusinessException(
                            "Nenhuma oferta de disciplina vinculada ao classroom_course_id: " + classroomCourseId));
        }
        throw new BusinessException(
                "Informe 'oferta_disciplina_id' ou 'classroom_course_id' para sincronizar via extensão.");
    }

    private String resolverClassroomCourseId(String informadoNaRequisicao, String cadastradoNaOferta) {
        if (informadoNaRequisicao != null && !informadoNaRequisicao.isBlank()) {
            return informadoNaRequisicao.trim();
        }
        if (cadastradoNaOferta != null && !cadastradoNaOferta.isBlank()) {
            return cadastradoNaOferta.trim();
        }
        throw new BusinessException(
                "A oferta de disciplina não possui 'classroom_course_id' vinculado e nenhum foi informado na requisição.");
    }

    private Optional<ItemSincronizacaoCanonico> converterAtividade(ClassroomCourseWorkDto dto) {
        if (dto == null || dto.id() == null || dto.id().isBlank()) {
            return Optional.empty();
        }
        String titulo = (dto.title() != null && !dto.title().isBlank())
                ? truncar(dto.title().trim(), MAX_TITULO)
                : "Atividade do Google Classroom";
        String conteudo = montarConteudoComLinks(dto.description(), dto.materialLinks(), titulo);
        return Optional.of(new ItemSincronizacaoCanonico(
                truncar(dto.id().trim(), MAX_EXTERNAL_ID),
                TipoMaterialClassroomEnum.ATIVIDADE,
                titulo,
                conteudo,
                null,
                sanitizarUrlOpcional(dto.alternateLink()),
                null,
                parseOffsetDateTimeFlexivel(dto.creationTime()),
                parseOffsetDateTimeFlexivel(dto.dueDateIso())
        ));
    }

    private Optional<ItemSincronizacaoCanonico> converterAviso(ClassroomAnnouncementDto dto) {
        if (dto == null || dto.id() == null || dto.id().isBlank()) {
            return Optional.empty();
        }
        String textoBase = dto.text() != null ? dto.text().trim() : "";
        String titulo = extrairTituloDeTexto(textoBase, "Aviso do Google Classroom");
        String conteudo = montarConteudoComLinks(textoBase, dto.materialLinks(), titulo);
        return Optional.of(new ItemSincronizacaoCanonico(
                truncar(dto.id().trim(), MAX_EXTERNAL_ID),
                TipoMaterialClassroomEnum.AVISO,
                titulo,
                conteudo,
                null,
                sanitizarUrlOpcional(dto.alternateLink()),
                null,
                parseOffsetDateTimeFlexivel(dto.creationTime()),
                null
        ));
    }

    private Optional<ItemSincronizacaoCanonico> converterMaterial(ClassroomMaterialDto dto) {
        if (dto == null || dto.id() == null || dto.id().isBlank()) {
            return Optional.empty();
        }
        String titulo = (dto.title() != null && !dto.title().isBlank())
                ? truncar(dto.title().trim(), MAX_TITULO)
                : "Material de Apoio do Google Classroom";
        String conteudo = montarConteudoComLinks(dto.description(), dto.materialLinks(), titulo);
        return Optional.of(new ItemSincronizacaoCanonico(
                truncar(dto.id().trim(), MAX_EXTERNAL_ID),
                TipoMaterialClassroomEnum.MATERIAL_APOIO,
                titulo,
                conteudo,
                null,
                sanitizarUrlOpcional(dto.alternateLink()),
                null,
                parseOffsetDateTimeFlexivel(dto.creationTime()),
                null
        ));
    }

    private boolean atualizarCamposSeAlterados(MaterialClassroom existente, ItemSincronizacaoCanonico novo) {
        boolean alterado = false;
        if (!Objects.equals(existente.getTitulo(), novo.titulo())) {
            existente.setTitulo(novo.titulo());
            alterado = true;
        }
        if (!Objects.equals(existente.getConteudoExtraido(), novo.conteudoExtraido())) {
            existente.setConteudoExtraido(novo.conteudoExtraido());
            alterado = true;
        }
        if (novo.tipoMaterial() != null && existente.getTipoMaterial() != novo.tipoMaterial()) {
            existente.setTipoMaterial(novo.tipoMaterial());
            alterado = true;
        }
        if (novo.resumoIa() != null && !Objects.equals(existente.getResumoIa(), novo.resumoIa())) {
            existente.setResumoIa(novo.resumoIa());
            alterado = true;
        }
        if (novo.urlOriginal() != null && !Objects.equals(existente.getUrlOriginal(), novo.urlOriginal())) {
            existente.setUrlOriginal(novo.urlOriginal());
            alterado = true;
        }
        if (novo.storageBucketPath() != null
                && !Objects.equals(existente.getStorageBucketPath(), novo.storageBucketPath())) {
            existente.setStorageBucketPath(novo.storageBucketPath());
            alterado = true;
        }
        if (novo.dataEntregaLimite() != null
                && !Objects.equals(existente.getDataEntregaLimite(), novo.dataEntregaLimite())) {
            existente.setDataEntregaLimite(novo.dataEntregaLimite());
            alterado = true;
        }
        return alterado;
    }

    private String montarTextoParaEmbedding(MaterialClassroom material) {
        StringBuilder sb = new StringBuilder();
        if (material.getTipoMaterial() != null) {
            sb.append('[').append(material.getTipoMaterial().name()).append("] ");
        }
        if (material.getTitulo() != null && !material.getTitulo().isBlank()) {
            sb.append(material.getTitulo().trim()).append('\n');
        }
        if (material.getConteudoExtraido() != null && !material.getConteudoExtraido().isBlank()) {
            sb.append(material.getConteudoExtraido().trim());
        }
        if (material.getResumoIa() != null && !material.getResumoIa().isBlank()) {
            sb.append("\nResumo: ").append(material.getResumoIa().trim());
        }
        String texto = sb.toString().trim();
        return texto.length() > MAX_TEXTO_EMBEDDING ? texto.substring(0, MAX_TEXTO_EMBEDDING) : texto;
    }

    private String montarConteudoComLinks(String descricao, List<String> links, String fallbackTitulo) {
        StringBuilder sb = new StringBuilder();
        if (descricao != null && !descricao.isBlank()) {
            sb.append(descricao.trim());
        } else {
            sb.append(fallbackTitulo);
        }
        if (links != null && !links.isEmpty()) {
            sb.append("\nAnexos/Links:");
            for (String link : links) {
                String seguro = sanitizarUrlOpcional(link);
                if (seguro != null) {
                    sb.append("\n- ").append(seguro);
                }
            }
        }
        return sb.toString().trim();
    }

    private String extrairTituloDeTexto(String texto, String fallback) {
        if (texto == null || texto.isBlank()) {
            return fallback;
        }
        int quebra = texto.indexOf('\n');
        String primeiraLinha = (quebra > 0 ? texto.substring(0, quebra) : texto).trim();
        if (primeiraLinha.isEmpty()) {
            return fallback;
        }
        return truncar(primeiraLinha, Math.min(120, MAX_TITULO));
    }

    private OffsetDateTime parseOffsetDateTimeFlexivel(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String limpo = valor.trim();
        try {
            return OffsetDateTime.parse(limpo);
        } catch (DateTimeParseException ignored) {
            try {
                LocalDate data = LocalDate.parse(limpo);
                return data.atTime(23, 59).atOffset(ZoneOffset.UTC);
            } catch (DateTimeParseException ex) {
                return null;
            }
        }
    }

    private String sanitizarUrlOpcional(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String limpa = url.trim();
        try {
            URI uri = URI.create(limpa);
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
            if (!"https".equals(scheme) && !"http".equals(scheme)) {
                throw new BusinessException("URL de material inválida: apenas HTTP e HTTPS são permitidos.");
            }
            return limpa;
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("URL de material malformada no payload de sincronização.");
        }
    }

    private String validarStorageBucketPathOpcional(String path) {
        String limpo = limparTextoOpcional(path);
        if (limpo == null) {
            return null;
        }
        if (limpo.contains("..") || limpo.contains("//")
                || !STORAGE_BUCKET_PATH_PATTERN.matcher(limpo).matches()) {
            throw new BusinessException(
                    "Caminho de storage inválido (storage_bucket_path): utilize apenas caracteres alfanuméricos, '.', '_', '-' e '/', sem '..' ou '//'.");
        }
        return limpo;
    }

    private String limparTextoOpcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return valor.trim();
    }

    private String truncar(String valor, int maxLen) {
        return valor.length() > maxLen ? valor.substring(0, maxLen) : valor;
    }

    private record ItemSincronizacaoCanonico(
            String externalActivityId,
            TipoMaterialClassroomEnum tipoMaterial,
            String titulo,
            String conteudoExtraido,
            String resumoIa,
            String urlOriginal,
            String storageBucketPath,
            OffsetDateTime dataPublicacaoOrigem,
            OffsetDateTime dataEntregaLimite
    ) {
    }
}

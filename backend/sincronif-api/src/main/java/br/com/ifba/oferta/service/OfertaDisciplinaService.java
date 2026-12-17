package br.com.ifba.oferta.service;

import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.oferta.entity.HorarioOferta;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.HorarioOfertaRepository;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.periodoletivo.entity.DiaCalendarioBase;
import br.com.ifba.periodoletivo.entity.PeriodoLetivo;
import br.com.ifba.periodoletivo.entity.SabadoReferencia;
import br.com.ifba.periodoletivo.repository.DiaCalendarioBaseRepository;
import br.com.ifba.periodoletivo.repository.PeriodoLetivoRepository;
import br.com.ifba.periodoletivo.repository.SabadoReferenciaRepository;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.turmabase.repository.TurmaBaseRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.text.Collator;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Implementação do serviço de regras de negócio de OfertaDisciplina, incluindo geração
 * automática de sessões de aula respeitando DiaCalendarioBase e SabadoReferencia (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class OfertaDisciplinaService implements OfertaDisciplinaIService {

    private static final EnumSet<PapelUsuarioEnum> PAPEIS_ESTUDANTIS = EnumSet.of(
            PapelUsuarioEnum.ESTUDANTE,
            PapelUsuarioEnum.REPRESENTANTE_TURMA,
            PapelUsuarioEnum.MEMBRO_DA
    );

    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final HorarioOfertaRepository horarioOfertaRepository;
    private final SessaoAulaRepository sessaoAulaRepository;
    private final CursoRepository cursoRepository;
    private final PeriodoLetivoRepository periodoLetivoRepository;
    private final DiaCalendarioBaseRepository diaCalendarioBaseRepository;
    private final SabadoReferenciaRepository sabadoReferenciaRepository;
    private final DisciplinaRepository disciplinaRepository;
    private final TurmaBaseRepository turmaBaseRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final MatriculaRepository matriculaRepository;
    private final UsuarioRepository usuarioRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<OfertaDisciplina> findAll(Pageable pageable) {
        log.info("Listando ofertas de disciplina paginadas: pagina={}, tamanho={}",
                pageable.getPageNumber(), pageable.getPageSize());
        Optional<Usuario> docenteUsuarioOpt = resolverUsuarioDocenteAutenticado();
        if (docenteUsuarioOpt.isPresent()) {
            List<OfertaDisciplina> minhasOfertas = listarOfertasAtivasDoDocente(docenteUsuarioOpt.get().getId());
            return paginarLista(minhasOfertas, pageable);
        }
        Optional<Usuario> estudanteUsuarioOpt = resolverUsuarioEstudanteAutenticado();
        if (estudanteUsuarioOpt.isPresent()) {
            List<OfertaDisciplina> matriculadas = listarOfertasMatriculadasDoEstudante(estudanteUsuarioOpt.get().getId());
            return paginarLista(matriculadas, pageable);
        }
        return ofertaDisciplinaRepository.findAll(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OfertaDisciplina> findByCursoId(Long cursoId, Pageable pageable) {
        if (cursoId == null || !cursoRepository.existsById(cursoId)) {
            throw new BusinessException("Curso não encontrado para o id: " + cursoId);
        }
        log.info("Listando ofertas de disciplina do curso id={}", cursoId);
        Optional<Usuario> docenteUsuarioOpt = resolverUsuarioDocenteAutenticado();
        if (docenteUsuarioOpt.isPresent()) {
            List<OfertaDisciplina> filtradas = listarOfertasAtivasDoDocente(docenteUsuarioOpt.get().getId()).stream()
                    .filter(oferta -> cursoId.equals(oferta.getCursoId()))
                    .toList();
            return paginarLista(filtradas, pageable);
        }
        Optional<Usuario> estudanteUsuarioOpt = resolverUsuarioEstudanteAutenticado();
        if (estudanteUsuarioOpt.isPresent()) {
            List<OfertaDisciplina> filtradas = listarOfertasMatriculadasDoEstudante(estudanteUsuarioOpt.get().getId())
                    .stream()
                    .filter(oferta -> cursoId.equals(oferta.getCursoId()))
                    .toList();
            return paginarLista(filtradas, pageable);
        }
        return ofertaDisciplinaRepository.findByCursoId(cursoId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OfertaDisciplina> findByPeriodoLetivoId(Long periodoLetivoId, Pageable pageable) {
        if (periodoLetivoId == null || !periodoLetivoRepository.existsById(periodoLetivoId)) {
            throw new BusinessException("Período letivo não encontrado para o id: " + periodoLetivoId);
        }
        log.info("Listando ofertas de disciplina do período letivo id={}", periodoLetivoId);
        Optional<Usuario> docenteUsuarioOpt = resolverUsuarioDocenteAutenticado();
        if (docenteUsuarioOpt.isPresent()) {
            List<OfertaDisciplina> filtradas = listarOfertasAtivasDoDocente(docenteUsuarioOpt.get().getId()).stream()
                    .filter(oferta -> periodoLetivoId.equals(oferta.getPeriodoLetivoId()))
                    .toList();
            return paginarLista(filtradas, pageable);
        }
        Optional<Usuario> estudanteUsuarioOpt = resolverUsuarioEstudanteAutenticado();
        if (estudanteUsuarioOpt.isPresent()) {
            List<OfertaDisciplina> filtradas = listarOfertasMatriculadasDoEstudante(estudanteUsuarioOpt.get().getId())
                    .stream()
                    .filter(oferta -> periodoLetivoId.equals(oferta.getPeriodoLetivoId()))
                    .toList();
            return paginarLista(filtradas, pageable);
        }
        return ofertaDisciplinaRepository.findByPeriodoLetivoId(periodoLetivoId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public OfertaDisciplina findById(Long id) {
        log.info("Buscando oferta de disciplina por id={}", id);
        return ofertaDisciplinaRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Oferta de disciplina não encontrada para o id: " + id));
    }

    @Override
    @Transactional
    public OfertaDisciplina save(OfertaDisciplina oferta) {
        normalizarCampos(oferta);
        validarRegrasNegocio(oferta, false);
        log.info("Salvando nova oferta de disciplina diarioSuap={} cursoId={} turmaBaseId={}",
                oferta.getDiarioSuap(), oferta.getCursoId(), oferta.getTurmaBaseId());
        return ofertaDisciplinaRepository.save(oferta);
    }

    @Override
    @Transactional
    public void update(OfertaDisciplina oferta) {
        if (oferta.getId() == null) {
            throw new BusinessException(
                    "O identificador da oferta de disciplina é obrigatório para atualização.");
        }
        OfertaDisciplina existente = ofertaDisciplinaRepository.findById(oferta.getId())
                .orElseThrow(() -> new BusinessException(
                        "Oferta de disciplina não encontrada para o id: " + oferta.getId()));

        normalizarCampos(oferta);
        validarRegrasNegocio(oferta, true);
        oferta.setCriadoEm(existente.getCriadoEm());

        log.info("Atualizando oferta de disciplina id={} diarioSuap={}",
                oferta.getId(), oferta.getDiarioSuap());
        ofertaDisciplinaRepository.save(oferta);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        OfertaDisciplina existente = ofertaDisciplinaRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Oferta de disciplina não encontrada para o id: " + id));
        log.info("Removendo oferta de disciplina id={} diarioSuap={}",
                existente.getId(), existente.getDiarioSuap());
        ofertaDisciplinaRepository.delete(existente);
    }

    @Override
    @Transactional
    public GeracaoSessoesResultado gerarSessoes(Long ofertaId) {
        OfertaDisciplina oferta = ofertaDisciplinaRepository.findById(ofertaId)
                .orElseThrow(() -> new BusinessException(
                        "Oferta de disciplina não encontrada para o id: " + ofertaId));

        if (!Boolean.TRUE.equals(oferta.getAtiva())) {
            throw new BusinessException(
                    "Não é possível gerar sessões para uma oferta de disciplina inativa.");
        }

        PeriodoLetivo periodo = periodoLetivoRepository.findById(oferta.getPeriodoLetivoId())
                .orElseThrow(() -> new BusinessException(
                        "Período letivo não encontrado para o id: " + oferta.getPeriodoLetivoId()));

        List<HorarioOferta> horariosAtivos = horarioOfertaRepository.findByOfertaDisciplinaIdAndAtivoTrue(ofertaId);
        if (horariosAtivos.isEmpty()) {
            throw new BusinessException(
                    "A oferta de disciplina id=" + ofertaId + " não possui horários semanais ativos cadastrados.");
        }

        Map<LocalDate, DiaCalendarioBase> calendarioPorData = diaCalendarioBaseRepository
                .findByPeriodoLetivoId(periodo.getId(), Pageable.unpaged())
                .getContent()
                .stream()
                .collect(Collectors.toMap(
                        DiaCalendarioBase::getDataReferencia,
                        Function.identity(),
                        (a, b) -> b
                ));

        Map<LocalDate, SabadoReferencia> sabadosPorData = sabadoReferenciaRepository
                .findByPeriodoLetivoId(periodo.getId(), Pageable.unpaged())
                .getContent()
                .stream()
                .collect(Collectors.toMap(
                        SabadoReferencia::getDataSabado,
                        Function.identity(),
                        (a, b) -> b
                ));

        List<SessaoAula> novasSessoes = new ArrayList<>();
        int totalIgnoradasExistentes = 0;

        for (LocalDate data = periodo.getDataInicio(); !data.isAfter(periodo.getDataFim()); data = data.plusDays(1)) {
            if (data.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }

            DiaCalendarioBase diaCalendario = calendarioPorData.get(data);
            if (diaCalendario != null && !Boolean.TRUE.equals(diaCalendario.getEhDiaLetivo())) {
                continue;
            }

            DiaSemanaEnum diaSemanaEfetivo = resolverDiaSemanaEfetivo(data, diaCalendario, sabadosPorData.get(data));
            if (diaSemanaEfetivo == null) {
                continue;
            }

            for (HorarioOferta horario : horariosAtivos) {
                if (horario.getDiaSemana() != diaSemanaEfetivo) {
                    continue;
                }

                boolean jaExiste = sessaoAulaRepository
                        .existsByOfertaDisciplinaIdAndFaixaHorarioIdAndDataAulaAndExcluidoEmIsNull(
                                oferta.getId(), horario.getFaixaHorarioId(), data);
                if (jaExiste) {
                    totalIgnoradasExistentes++;
                    continue;
                }

                SessaoAula sessao = new SessaoAula();
                sessao.setCursoId(oferta.getCursoId());
                sessao.setOfertaDisciplinaId(oferta.getId());
                sessao.setHorarioOfertaId(horario.getId());
                sessao.setFaixaHorarioId(horario.getFaixaHorarioId());
                sessao.setDocenteEfetivoId(oferta.getDocenteResponsavelId());
                sessao.setDataAula(data);
                sessao.setStatus(StatusSessaoAulaEnum.CONFIRMADA);
                sessao.setSalaUtilizada(
                        (horario.getSalaEspecifica() != null && !horario.getSalaEspecifica().isBlank())
                                ? horario.getSalaEspecifica()
                                : oferta.getSalaPadrao()
                );
                sessao.setConfirmadaPeloDocente(Boolean.TRUE);
                novasSessoes.add(sessao);
            }
        }

        List<SessaoAula> sessoesSalvas = novasSessoes.isEmpty()
                ? List.of()
                : sessaoAulaRepository.saveAll(novasSessoes);

        log.info("Geração de sessões concluída para ofertaId={} periodoId={}: geradas={}, ignoradasExistentes={}",
                oferta.getId(), periodo.getId(), sessoesSalvas.size(), totalIgnoradasExistentes);

        return new GeracaoSessoesResultado(
                oferta.getId(),
                periodo.getId(),
                totalIgnoradasExistentes,
                sessoesSalvas
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Disciplina> buscarDisciplinasPorIds(Collection<Long> disciplinaIds) {
        if (disciplinaIds == null || disciplinaIds.isEmpty()) {
            return Map.of();
        }
        Set<Long> idsValidos = disciplinaIds.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (idsValidos.isEmpty()) {
            return Map.of();
        }
        return disciplinaRepository.findAllById(idsValidos).stream()
                .collect(Collectors.toMap(
                        Disciplina::getId,
                        Function.identity(),
                        (a, b) -> a
                ));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OfertaDisciplina> listarMinhasOfertasMatriculadas() {
        Long usuarioId = AuthContextHolder.getUsuarioId();
        if (usuarioId == null) {
            throw new BusinessException("Usuário não autenticado para consultar ofertas matriculadas.");
        }

        Optional<Usuario> docenteUsuarioOpt = resolverUsuarioDocenteAutenticado();
        if (docenteUsuarioOpt.isPresent()) {
            List<OfertaDisciplina> ofertasDocente = new ArrayList<>(listarOfertasAtivasDoDocente(usuarioId));
            ordenarOfertasPorDisciplina(ofertasDocente);
            log.info("Listando {} oferta(s) ativa(s) do docente usuarioId={}", ofertasDocente.size(), usuarioId);
            return ofertasDocente;
        }

        List<OfertaDisciplina> ofertas = listarOfertasMatriculadasDoEstudante(usuarioId);
        log.info("Listando {} oferta(s) matriculada(s) para usuarioId={}", ofertas.size(), usuarioId);
        return ofertas;
    }

    private Optional<Usuario> resolverUsuarioDocenteAutenticado() {
        Long usuarioId = AuthContextHolder.getUsuarioId();
        if (usuarioId == null) {
            return Optional.empty();
        }
        return usuarioRepository.findById(usuarioId)
                .filter(u -> Boolean.TRUE.equals(u.getAtivo()))
                .filter(u -> u.getPapelPrincipal() == PapelUsuarioEnum.DOCENTE);
    }

    private Optional<Usuario> resolverUsuarioEstudanteAutenticado() {
        Long usuarioId = AuthContextHolder.getUsuarioId();
        if (usuarioId == null) {
            return Optional.empty();
        }
        return usuarioRepository.findById(usuarioId)
                .filter(u -> Boolean.TRUE.equals(u.getAtivo()))
                .filter(u -> u.getPapelPrincipal() != null && PAPEIS_ESTUDANTIS.contains(u.getPapelPrincipal()));
    }

    private List<OfertaDisciplina> listarOfertasMatriculadasDoEstudante(Long usuarioId) {
        PerfilEstudante perfil = perfilEstudanteRepository.findByUsuarioId(usuarioId)
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                .orElse(null);
        if (perfil == null || perfil.getId() == null) {
            return List.of();
        }

        List<Matricula> matriculasAtivas = matriculaRepository
                .findByPerfilEstudanteIdAndStatus(perfil.getId(), StatusMatriculaEnum.CURSANDO);
        Set<Long> ofertaIds = matriculasAtivas.stream()
                .map(Matricula::getOfertaDisciplinaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        if (ofertaIds.isEmpty()) {
            return List.of();
        }

        List<OfertaDisciplina> ofertas = new ArrayList<>(ofertaDisciplinaRepository.findAllById(ofertaIds));
        ordenarOfertasPorDisciplina(ofertas);
        return ofertas;
    }

    private List<OfertaDisciplina> listarOfertasAtivasDoDocente(Long usuarioId) {
        Optional<PerfilDocente> perfilOpt = perfilDocenteRepository.findByUsuarioId(usuarioId)
                .filter(perfil -> Boolean.TRUE.equals(perfil.getAtivo()));
        if (perfilOpt.isEmpty()) {
            return List.of();
        }
        Long perfilDocenteId = perfilOpt.get().getId();
        List<OfertaDisciplina> ofertas = new ArrayList<>(
                ofertaDisciplinaRepository.findAtivasPorDocente(perfilDocenteId));
        ordenarOfertasPorDisciplina(ofertas);
        return ofertas;
    }

    private void ordenarOfertasPorDisciplina(List<OfertaDisciplina> ofertas) {
        if (ofertas == null || ofertas.isEmpty()) {
            return;
        }
        Map<Long, Disciplina> disciplinasPorId = buscarDisciplinasPorIds(
                ofertas.stream().map(OfertaDisciplina::getDisciplinaId).toList());
        Collator collator = Collator.getInstance(Locale.forLanguageTag("pt-BR"));
        collator.setStrength(Collator.PRIMARY);
        ofertas.sort(Comparator.comparing((OfertaDisciplina oferta) -> {
            Disciplina disciplina = disciplinasPorId.get(oferta.getDisciplinaId());
            if (disciplina != null && disciplina.getNome() != null && !disciplina.getNome().isBlank()) {
                return disciplina.getNome();
            }
            return oferta.getDiarioSuap() != null ? oferta.getDiarioSuap() : "";
        }, collator).thenComparing(OfertaDisciplina::getId, Comparator.nullsLast(Comparator.naturalOrder())));
    }

    private Page<OfertaDisciplina> paginarLista(List<OfertaDisciplina> itens, Pageable pageable) {
        if (itens == null || itens.isEmpty()) {
            return Page.empty(pageable);
        }
        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(itens, Pageable.unpaged(), itens.size());
        }
        int inicio = (int) Math.min(pageable.getOffset(), itens.size());
        int fim = Math.min(inicio + pageable.getPageSize(), itens.size());
        return new PageImpl<>(itens.subList(inicio, fim), pageable, itens.size());
    }

    private DiaSemanaEnum resolverDiaSemanaEfetivo(
            LocalDate data,
            DiaCalendarioBase diaCalendario,
            SabadoReferencia sabadoReferencia) {
        if (data.getDayOfWeek() == DayOfWeek.SATURDAY) {
            if (sabadoReferencia != null && sabadoReferencia.getDiaSemanaReferencia() != null) {
                return sabadoReferencia.getDiaSemanaReferencia();
            }
            if (diaCalendario != null && Boolean.TRUE.equals(diaCalendario.getEhDiaLetivo())) {
                return DiaSemanaEnum.SABADO;
            }
            return null;
        }
        return switch (data.getDayOfWeek()) {
            case MONDAY -> DiaSemanaEnum.SEGUNDA;
            case TUESDAY -> DiaSemanaEnum.TERCA;
            case WEDNESDAY -> DiaSemanaEnum.QUARTA;
            case THURSDAY -> DiaSemanaEnum.QUINTA;
            case FRIDAY -> DiaSemanaEnum.SEXTA;
            default -> null;
        };
    }

    private void normalizarCampos(OfertaDisciplina oferta) {
        if (oferta.getDiarioSuap() != null) {
            oferta.setDiarioSuap(oferta.getDiarioSuap().trim().toUpperCase());
        }
        if (oferta.getCodigoOferta() == null || oferta.getCodigoOferta().isBlank()) {
            oferta.setCodigoOferta(oferta.getDiarioSuap());
        } else {
            oferta.setCodigoOferta(oferta.getCodigoOferta().trim().toUpperCase());
        }
        if (oferta.getSalaPadrao() != null) {
            oferta.setSalaPadrao(oferta.getSalaPadrao().trim());
        }
        if (oferta.getClassroomLink() != null) {
            oferta.setClassroomLink(oferta.getClassroomLink().trim());
            if (oferta.getClassroomLink().isBlank()) {
                oferta.setClassroomLink(null);
            }
        }
    }

    private void validarRegrasNegocio(OfertaDisciplina oferta, boolean isUpdate) {
        if (oferta.getCursoId() == null || !cursoRepository.existsById(oferta.getCursoId())) {
            throw new BusinessException("Curso não encontrado para o id: " + oferta.getCursoId());
        }
        if (oferta.getPeriodoLetivoId() == null || !periodoLetivoRepository.existsById(oferta.getPeriodoLetivoId())) {
            throw new BusinessException("Período letivo não encontrado para o id: " + oferta.getPeriodoLetivoId());
        }

        Disciplina disciplina = disciplinaRepository.findById(oferta.getDisciplinaId())
                .orElseThrow(() -> new BusinessException(
                        "Disciplina não encontrada para o id: " + oferta.getDisciplinaId()));
        if (!oferta.getCursoId().equals(disciplina.getCursoId())) {
            throw new BusinessException("A disciplina informada não pertence ao curso da oferta.");
        }

        if (oferta.getTurmaBaseId() != null && !turmaBaseRepository.existsById(oferta.getTurmaBaseId())) {
            throw new BusinessException("Turma base não encontrada para o id: " + oferta.getTurmaBaseId());
        }

        if (oferta.getDocenteResponsavelId() == null
                || !perfilDocenteRepository.existsById(oferta.getDocenteResponsavelId())) {
            throw new BusinessException(
                    "Docente responsável não encontrado para o id: " + oferta.getDocenteResponsavelId());
        }

        if (oferta.getDocenteApoioId() != null) {
            if (!perfilDocenteRepository.existsById(oferta.getDocenteApoioId())) {
                throw new BusinessException(
                        "Docente de apoio não encontrado para o id: " + oferta.getDocenteApoioId());
            }
            if (oferta.getDocenteApoioId().equals(oferta.getDocenteResponsavelId())) {
                throw new BusinessException(
                        "O docente de apoio não pode ser o mesmo que o docente responsável.");
            }
        }

        if (oferta.getClassroomLink() != null) {
            validarUrlHttp(oferta.getClassroomLink());
        }

        boolean diarioDuplicado = isUpdate
                ? ofertaDisciplinaRepository.existsByDiarioSuapIgnoreCaseAndIdNot(
                        oferta.getDiarioSuap(), oferta.getId())
                : ofertaDisciplinaRepository.existsByDiarioSuapIgnoreCase(oferta.getDiarioSuap());
        if (diarioDuplicado) {
            throw new BusinessException(
                    "Já existe oferta de disciplina cadastrada com o diário SUAP: " + oferta.getDiarioSuap());
        }

        boolean codigoDuplicado = isUpdate
                ? ofertaDisciplinaRepository.existsByCodigoOfertaIgnoreCaseAndIdNot(
                        oferta.getCodigoOferta(), oferta.getId())
                : ofertaDisciplinaRepository.existsByCodigoOfertaIgnoreCase(oferta.getCodigoOferta());
        if (codigoDuplicado) {
            throw new BusinessException(
                    "Já existe oferta de disciplina cadastrada com o código de oferta: " + oferta.getCodigoOferta());
        }
    }

    private void validarUrlHttp(String url) {
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
                throw new BusinessException("O link do Google Classroom deve iniciar com http:// ou https://.");
            }
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("O link do Google Classroom informado é inválido.");
        }
    }
}

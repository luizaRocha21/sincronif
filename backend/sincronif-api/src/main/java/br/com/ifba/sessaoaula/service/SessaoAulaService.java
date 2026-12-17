package br.com.ifba.sessaoaula.service;

import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.HorarioOfertaRepository;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.sessaoaula.entity.AlertaDeslocamento;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Implementação do serviço de regras de negócio de SessaoAula com soft delete (excluidoEm),
 * isolamento estrito para o perfil DOCENTE e para perfis estudantis (exclusivamente matrículas
 * ativas {@code CURSANDO}), e alteração de status com recálculo em cascata RF12 (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class SessaoAulaService implements SessaoAulaIService {

    private static final EnumSet<StatusSessaoAulaEnum> STATUS_PERMITIDOS_ALTERACAO = EnumSet.of(
            StatusSessaoAulaEnum.PENDENTE,
            StatusSessaoAulaEnum.CONFIRMADA,
            StatusSessaoAulaEnum.NEGADA,
            StatusSessaoAulaEnum.ASSINCRONA,
            StatusSessaoAulaEnum.CANCELADA_DOCENTE
    );

    private static final EnumSet<StatusSessaoAulaEnum> STATUS_DISPARAM_CASCATA = EnumSet.of(
            StatusSessaoAulaEnum.NEGADA,
            StatusSessaoAulaEnum.ASSINCRONA,
            StatusSessaoAulaEnum.CANCELADA_DOCENTE
    );

    private static final ZoneId ZONA_BAHIA = ZoneId.of("America/Bahia");

    private static final EnumSet<StatusSessaoAulaEnum> STATUS_CANCELADOS_REPOSICAO = EnumSet.of(
            StatusSessaoAulaEnum.NEGADA,
            StatusSessaoAulaEnum.CANCELADA_DOCENTE,
            StatusSessaoAulaEnum.CANCELADA_INSTITUCIONAL
    );

    private static final EnumSet<StatusSessaoAulaEnum> STATUS_FUTUROS_ELEGIVEIS_REPOSICAO = EnumSet.of(
            StatusSessaoAulaEnum.NEGADA,
            StatusSessaoAulaEnum.CANCELADA_DOCENTE,
            StatusSessaoAulaEnum.CANCELADA_INSTITUCIONAL,
            StatusSessaoAulaEnum.PENDENTE,
            StatusSessaoAulaEnum.CONFIRMADA
    );

    private static final EnumSet<PapelUsuarioEnum> PAPEIS_ESTUDANTIS = EnumSet.of(
            PapelUsuarioEnum.ESTUDANTE,
            PapelUsuarioEnum.REPRESENTANTE_TURMA,
            PapelUsuarioEnum.MEMBRO_DA
    );

    private final SessaoAulaRepository sessaoAulaRepository;
    private final AlertaDeslocamentoIService alertaDeslocamentoService;
    private final CursoRepository cursoRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final HorarioOfertaRepository horarioOfertaRepository;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final UsuarioRepository usuarioRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final MatriculaRepository matriculaRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<SessaoAula> findAll(Pageable pageable) {
        log.info("Listando sessões de aula ativas paginadas: pagina={}, tamanho={}",
                pageable.getPageNumber(), pageable.getPageSize());
        Optional<EscopoDocenteSessoes> escopoDocenteOpt = resolverEscopoDocenteAutenticado();
        if (escopoDocenteOpt.isPresent()) {
            LocalDate hoje = LocalDate.now(ZONA_BAHIA);
            EscopoDocenteSessoes escopoDocente = escopoDocenteOpt.get();
            List<SessaoAula> todas = sessaoAulaRepository.findByExcluidoEmIsNull(Pageable.unpaged()).getContent();
            return filtrarEPaginar(
                    todas,
                    sessao -> escopoDocente.pertenceAoDocente(sessao)
                            && ehSessaoElegivelParaReposicao(sessao, hoje),
                    pageable
            );
        }
        Optional<EscopoEstudanteSessoes> escopoEstudanteOpt = resolverEscopoEstudanteAutenticado();
        if (escopoEstudanteOpt.isPresent()) {
            EscopoEstudanteSessoes escopoEstudante = escopoEstudanteOpt.get();
            if (escopoEstudante.ofertasMatriculadasIds().isEmpty()) {
                return Page.empty(pageable);
            }
            List<SessaoAula> todas = sessaoAulaRepository.findByExcluidoEmIsNull(Pageable.unpaged()).getContent();
            return filtrarEPaginar(todas, escopoEstudante::pertenceAoEstudante, pageable);
        }
        return sessaoAulaRepository.findByExcluidoEmIsNull(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SessaoAula> findByCursoId(Long cursoId, Pageable pageable) {
        if (cursoId == null || !cursoRepository.existsById(cursoId)) {
            throw new BusinessException("Curso não encontrado para o id: " + cursoId);
        }
        Optional<EscopoDocenteSessoes> escopoDocenteOpt = resolverEscopoDocenteAutenticado();
        if (escopoDocenteOpt.isPresent()) {
            List<SessaoAula> doCurso = sessaoAulaRepository
                    .findByCursoIdAndExcluidoEmIsNull(cursoId, Pageable.unpaged())
                    .getContent();
            return filtrarEPaginar(doCurso, escopoDocenteOpt.get()::pertenceAoDocente, pageable);
        }
        Optional<EscopoEstudanteSessoes> escopoEstudanteOpt = resolverEscopoEstudanteAutenticado();
        if (escopoEstudanteOpt.isPresent()) {
            EscopoEstudanteSessoes escopoEstudante = escopoEstudanteOpt.get();
            if (escopoEstudante.ofertasMatriculadasIds().isEmpty()) {
                return Page.empty(pageable);
            }
            List<SessaoAula> doCurso = sessaoAulaRepository
                    .findByCursoIdAndExcluidoEmIsNull(cursoId, Pageable.unpaged())
                    .getContent();
            return filtrarEPaginar(doCurso, escopoEstudante::pertenceAoEstudante, pageable);
        }
        return sessaoAulaRepository.findByCursoIdAndExcluidoEmIsNull(cursoId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SessaoAula> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable) {
        if (ofertaDisciplinaId == null || !ofertaDisciplinaRepository.existsById(ofertaDisciplinaId)) {
            throw new BusinessException(
                    "Oferta de disciplina não encontrada para o id: " + ofertaDisciplinaId);
        }
        Optional<EscopoDocenteSessoes> escopoDocenteOpt = resolverEscopoDocenteAutenticado();
        if (escopoDocenteOpt.isPresent()) {
            List<SessaoAula> daOferta = sessaoAulaRepository
                    .findByOfertaDisciplinaIdAndExcluidoEmIsNull(ofertaDisciplinaId, Pageable.unpaged())
                    .getContent();
            return filtrarEPaginar(daOferta, escopoDocenteOpt.get()::pertenceAoDocente, pageable);
        }
        Optional<EscopoEstudanteSessoes> escopoEstudanteOpt = resolverEscopoEstudanteAutenticado();
        if (escopoEstudanteOpt.isPresent()) {
            EscopoEstudanteSessoes escopoEstudante = escopoEstudanteOpt.get();
            if (!escopoEstudante.ofertasMatriculadasIds().contains(ofertaDisciplinaId)) {
                return Page.empty(pageable);
            }
            List<SessaoAula> daOferta = sessaoAulaRepository
                    .findByOfertaDisciplinaIdAndExcluidoEmIsNull(ofertaDisciplinaId, Pageable.unpaged())
                    .getContent();
            return filtrarEPaginar(daOferta, escopoEstudante::pertenceAoEstudante, pageable);
        }
        return sessaoAulaRepository.findByOfertaDisciplinaIdAndExcluidoEmIsNull(ofertaDisciplinaId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SessaoAula> findByDataAula(LocalDate dataAula, Pageable pageable) {
        Optional<EscopoDocenteSessoes> escopoDocenteOpt = resolverEscopoDocenteAutenticado();
        if (escopoDocenteOpt.isPresent()) {
            List<SessaoAula> doDia = sessaoAulaRepository.findByDataAulaAndExcluidoEmIsNull(dataAula);
            return filtrarEPaginar(doDia, escopoDocenteOpt.get()::pertenceAoDocente, pageable);
        }
        Optional<EscopoEstudanteSessoes> escopoEstudanteOpt = resolverEscopoEstudanteAutenticado();
        if (escopoEstudanteOpt.isPresent()) {
            EscopoEstudanteSessoes escopoEstudante = escopoEstudanteOpt.get();
            if (escopoEstudante.ofertasMatriculadasIds().isEmpty()) {
                return Page.empty(pageable);
            }
            List<SessaoAula> doDia = sessaoAulaRepository.findByDataAulaAndExcluidoEmIsNull(dataAula);
            return filtrarEPaginar(doDia, escopoEstudante::pertenceAoEstudante, pageable);
        }
        return sessaoAulaRepository.findByDataAulaAndExcluidoEmIsNull(dataAula, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public SessaoAula findById(Long id) {
        SessaoAula sessao = sessaoAulaRepository.findByIdAndExcluidoEmIsNull(id)
                .orElseThrow(() -> new BusinessException(
                        "Sessão de aula não encontrada para o id: " + id));
        Optional<EscopoDocenteSessoes> escopoDocenteOpt = resolverEscopoDocenteAutenticado();
        if (escopoDocenteOpt.isPresent() && !escopoDocenteOpt.get().pertenceAoDocente(sessao)) {
            throw new BusinessException("Acesso negado: esta sessão de aula não pertence ao docente autenticado.");
        }
        Optional<EscopoEstudanteSessoes> escopoEstudanteOpt = resolverEscopoEstudanteAutenticado();
        if (escopoEstudanteOpt.isPresent() && !escopoEstudanteOpt.get().pertenceAoEstudante(sessao)) {
            throw new BusinessException("Acesso negado: esta sessão de aula não pertence às suas matrículas ativas.");
        }
        return sessao;
    }

    @Override
    @Transactional
    public SessaoAula save(SessaoAula sessaoAula) {
        normalizarCampos(sessaoAula);
        validarRegrasNegocio(sessaoAula, false);
        Optional<EscopoDocenteSessoes> escopoOpt = resolverEscopoDocenteAutenticado();
        if (escopoOpt.isPresent() && !escopoOpt.get().pertenceAoDocente(sessaoAula)) {
            throw new BusinessException(
                    "Acesso negado: o docente só pode cadastrar sessões de aula nas suas próprias ofertas.");
        }
        sessaoAula.setExcluidoEm(null);

        log.info("Salvando nova sessão de aula ofertaId={} data={} faixaId={}",
                sessaoAula.getOfertaDisciplinaId(), sessaoAula.getDataAula(), sessaoAula.getFaixaHorarioId());
        SessaoAula salva = sessaoAulaRepository.save(sessaoAula);
        alertaDeslocamentoService.recalcularCascataDoDia(salva.getDataAula());
        return salva;
    }

    @Override
    @Transactional
    public void update(SessaoAula sessaoAula) {
        if (sessaoAula.getId() == null) {
            throw new BusinessException("O identificador da sessão de aula é obrigatório para atualização.");
        }
        SessaoAula existente = sessaoAulaRepository.findByIdAndExcluidoEmIsNull(sessaoAula.getId())
                .orElseThrow(() -> new BusinessException(
                        "Sessão de aula não encontrada para o id: " + sessaoAula.getId()));

        Optional<EscopoDocenteSessoes> escopoOpt = resolverEscopoDocenteAutenticado();
        if (escopoOpt.isPresent()
                && (!escopoOpt.get().pertenceAoDocente(existente)
                || !escopoOpt.get().pertenceAoDocente(sessaoAula))) {
            throw new BusinessException(
                    "Acesso negado: o docente só pode atualizar suas próprias sessões de aula.");
        }

        LocalDate dataAnterior = existente.getDataAula();
        normalizarCampos(sessaoAula);
        validarRegrasNegocio(sessaoAula, true);

        sessaoAula.setCriadoEm(existente.getCriadoEm());
        sessaoAula.setExcluidoEm(null);
        log.info("Atualizando sessão de aula id={}", sessaoAula.getId());
        sessaoAulaRepository.save(sessaoAula);

        alertaDeslocamentoService.recalcularCascataDoDia(sessaoAula.getDataAula());
        if (dataAnterior != null && !dataAnterior.equals(sessaoAula.getDataAula())) {
            alertaDeslocamentoService.recalcularCascataDoDia(dataAnterior);
        }
    }

    /**
     * Realiza exclusão lógica (soft delete) preenchendo excluidoEm e recalcula os alertas do dia.
     *
     * @param id Identificador único da sessão de aula.
     */
    @Override
    @Transactional
    public void delete(Long id) {
        SessaoAula existente = sessaoAulaRepository.findByIdAndExcluidoEmIsNull(id)
                .orElseThrow(() -> new BusinessException(
                        "Sessão de aula não encontrada para o id: " + id));

        Optional<EscopoDocenteSessoes> escopoOpt = resolverEscopoDocenteAutenticado();
        if (escopoOpt.isPresent() && !escopoOpt.get().pertenceAoDocente(existente)) {
            throw new BusinessException(
                    "Acesso negado: o docente só pode excluir suas próprias sessões de aula.");
        }

        existente.setExcluidoEm(OffsetDateTime.now());
        sessaoAulaRepository.save(existente);
        log.info("Soft delete aplicado à sessão de aula id={} data={}",
                existente.getId(), existente.getDataAula());

        alertaDeslocamentoService.recalcularCascataDoDia(existente.getDataAula());
    }

    /**
     * Altera o status operacional de uma sessão (PENDENTE, CONFIRMADA, NEGADA ou ASSINCRONA)
     * com comentário docente opcional. Ao marcar NEGADA ou ASSINCRONA (ou ao reativar uma sessão
     * anteriormente cancelada), executa recálculo em cascata RF12 atualizando qtdAlunosAulaUnica
     * e menorSaidaAulaUnica das demais sessões do dia.
     *
     * @param id Identificador único da sessão de aula.
     * @param novoStatus Novo status (PENDENTE, CONFIRMADA, NEGADA ou ASSINCRONA).
     * @param comentarioDocente Comentário/justificativa docente opcional.
     * @return Resultado contendo sessão atualizada e alertas recalculados no dia.
     */
    @Override
    public AlteracaoStatusSessaoResultado alterarStatus(
            Long id, StatusSessaoAulaEnum novoStatus, String comentarioDocente) {
        if (novoStatus == null || !STATUS_PERMITIDOS_ALTERACAO.contains(novoStatus)) {
            throw new BusinessException(
                    "Status inválido para alteração operacional. Permitidos: PENDENTE, CONFIRMADA, NEGADA, ASSINCRONA ou CANCELADA_DOCENTE.");
        }

        SessaoAula sessao = sessaoAulaRepository.findByIdAndExcluidoEmIsNull(id)
                .orElseThrow(() -> new BusinessException(
                        "Sessão de aula não encontrada para o id: " + id));

        Optional<EscopoDocenteSessoes> escopoOpt = resolverEscopoDocenteAutenticado();
        if (escopoOpt.isPresent() && !escopoOpt.get().pertenceAoDocente(sessao)) {
            throw new BusinessException(
                    "Acesso negado: o docente só pode alterar o status das suas próprias sessões de aula.");
        }

        StatusSessaoAulaEnum statusAnterior = sessao.getStatus();
        String comentarioLimpo = comentarioDocente != null ? comentarioDocente.trim() : null;

        sessao.setStatus(novoStatus);
        sessao.setComentarioDocente(
                (comentarioLimpo != null && !comentarioLimpo.isBlank()) ? comentarioLimpo : null);
        sessao.setConfirmadaPeloDocente(Boolean.valueOf(novoStatus == StatusSessaoAulaEnum.CONFIRMADA));

        if (STATUS_DISPARAM_CASCATA.contains(novoStatus)
                && comentarioLimpo != null && !comentarioLimpo.isBlank()) {
            sessao.setMotivoAlteracao(comentarioLimpo);
        }

        SessaoAula atualizada = sessaoAulaRepository.save(sessao);
        log.info("Status da sessão id={} alterado de {} para {} na data={}",
                atualizada.getId(), statusAnterior, novoStatus, atualizada.getDataAula());

        boolean deveRecalcularCascata = atualizada.getDataAula() != null
                && (STATUS_DISPARAM_CASCATA.contains(novoStatus)
                        || (statusAnterior != null && STATUS_DISPARAM_CASCATA.contains(statusAnterior)));

        List<AlertaDeslocamento> alertasAtualizados = List.of();
        if (deveRecalcularCascata) {
            try {
                List<AlertaDeslocamento> recalculados =
                        alertaDeslocamentoService.recalcularCascataDoDia(atualizada.getDataAula());
                alertasAtualizados = recalculados != null ? recalculados : List.of();
            } catch (Exception ex) {
                log.warn("Falha não bloqueante ao persistir recálculo em cascata RF12 para sessão id={} data={}: {}",
                        atualizada.getId(), atualizada.getDataAula(), ex.getMessage(), ex);
                try {
                    List<AlertaDeslocamento> tempoReal =
                            alertaDeslocamentoService.calcularAlertasTempoRealDoDia(atualizada.getDataAula());
                    alertasAtualizados = tempoReal != null ? tempoReal : List.of();
                } catch (Exception fallbackEx) {
                    log.warn("Falha não bloqueante no fallback de alertas em tempo real para data={}: {}",
                            atualizada.getDataAula(), fallbackEx.getMessage());
                    alertasAtualizados = List.of();
                }
            }
        }

        return new AlteracaoStatusSessaoResultado(
                atualizada,
                deveRecalcularCascata,
                alertasAtualizados
        );
    }

    private Optional<EscopoDocenteSessoes> resolverEscopoDocenteAutenticado() {
        Long usuarioId = AuthContextHolder.getUsuarioId();
        if (usuarioId == null) {
            return Optional.empty();
        }
        Optional<Usuario> usuarioOpt = usuarioRepository.findById(usuarioId)
                .filter(u -> Boolean.TRUE.equals(u.getAtivo()));
        if (usuarioOpt.isEmpty() || usuarioOpt.get().getPapelPrincipal() != PapelUsuarioEnum.DOCENTE) {
            return Optional.empty();
        }
        Optional<PerfilDocente> perfilOpt = perfilDocenteRepository.findByUsuarioId(usuarioId)
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()));
        if (perfilOpt.isEmpty()) {
            return Optional.of(new EscopoDocenteSessoes(null, Set.of()));
        }
        Long perfilDocenteId = perfilOpt.get().getId();
        Set<Long> ofertasIds = ofertaDisciplinaRepository.findAtivasPorDocente(perfilDocenteId).stream()
                .map(OfertaDisciplina::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return Optional.of(new EscopoDocenteSessoes(perfilDocenteId, ofertasIds));
    }

    private Optional<EscopoEstudanteSessoes> resolverEscopoEstudanteAutenticado() {
        Long usuarioId = AuthContextHolder.getUsuarioId();
        if (usuarioId == null) {
            return Optional.empty();
        }
        Optional<Usuario> usuarioOpt = usuarioRepository.findById(usuarioId)
                .filter(u -> Boolean.TRUE.equals(u.getAtivo()));
        if (usuarioOpt.isEmpty()
                || usuarioOpt.get().getPapelPrincipal() == null
                || !PAPEIS_ESTUDANTIS.contains(usuarioOpt.get().getPapelPrincipal())) {
            return Optional.empty();
        }
        Optional<PerfilEstudante> perfilOpt = perfilEstudanteRepository.findByUsuarioId(usuarioId)
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()));
        if (perfilOpt.isEmpty() || perfilOpt.get().getId() == null) {
            return Optional.of(new EscopoEstudanteSessoes(Set.of()));
        }
        Set<Long> ofertasMatriculadasIds = matriculaRepository
                .findByPerfilEstudanteIdAndStatus(perfilOpt.get().getId(), StatusMatriculaEnum.CURSANDO)
                .stream()
                .map(Matricula::getOfertaDisciplinaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return Optional.of(new EscopoEstudanteSessoes(ofertasMatriculadasIds));
    }

    private Page<SessaoAula> filtrarEPaginar(
            List<SessaoAula> sessoes, Predicate<SessaoAula> filtro, Pageable pageable) {
        if (sessoes == null || sessoes.isEmpty()) {
            return Page.empty(pageable);
        }
        List<SessaoAula> filtradas = sessoes.stream()
                .filter(filtro)
                .sorted(Comparator
                        .comparing(SessaoAula::getDataAula, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(SessaoAula::getFaixaHorarioId, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(SessaoAula::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        if (filtradas.isEmpty()) {
            return Page.empty(pageable);
        }
        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(filtradas, Pageable.unpaged(), filtradas.size());
        }
        int inicio = (int) Math.min(pageable.getOffset(), filtradas.size());
        int fim = Math.min(inicio + pageable.getPageSize(), filtradas.size());
        return new PageImpl<>(filtradas.subList(inicio, fim), pageable, filtradas.size());
    }

    /**
     * Regra de elegibilidade para o seletor de "Reposições &amp; Acordos" do docente:
     * <ul>
     *     <li>Datas passadas ({@code dataAula < hoje}): somente sessões {@code NEGADA} ou {@code CANCELADA}.</li>
     *     <li>Hoje e datas futuras ({@code dataAula >= hoje}): sessões {@code NEGADA}, {@code CANCELADA},
     *         {@code PENDENTE} ou {@code CONFIRMADA} futura ainda passível de remarcação.</li>
     * </ul>
     */
    public static boolean ehSessaoElegivelParaReposicao(SessaoAula sessao, LocalDate hoje) {
        if (sessao == null || sessao.getDataAula() == null || sessao.getStatus() == null) {
            return false;
        }
        LocalDate referencia = hoje != null ? hoje : LocalDate.now(ZONA_BAHIA);
        if (sessao.getDataAula().isBefore(referencia)) {
            return STATUS_CANCELADOS_REPOSICAO.contains(sessao.getStatus());
        }
        return STATUS_FUTUROS_ELEGIVEIS_REPOSICAO.contains(sessao.getStatus());
    }

    private record EscopoDocenteSessoes(Long perfilDocenteId, Set<Long> ofertasAtivasIds) {
        boolean pertenceAoDocente(SessaoAula sessao) {
            if (sessao == null || perfilDocenteId == null) {
                return false;
            }
            if (perfilDocenteId.equals(sessao.getDocenteEfetivoId())) {
                return true;
            }
            return sessao.getOfertaDisciplinaId() != null
                    && ofertasAtivasIds.contains(sessao.getOfertaDisciplinaId());
        }
    }

    private record EscopoEstudanteSessoes(Set<Long> ofertasMatriculadasIds) {
        boolean pertenceAoEstudante(SessaoAula sessao) {
            if (sessao == null || sessao.getOfertaDisciplinaId() == null) {
                return false;
            }
            return ofertasMatriculadasIds.contains(sessao.getOfertaDisciplinaId());
        }
    }

    private void normalizarCampos(SessaoAula sessao) {
        if (sessao.getSalaUtilizada() != null) {
            sessao.setSalaUtilizada(sessao.getSalaUtilizada().trim());
        }
        if (sessao.getComentarioDocente() != null) {
            sessao.setComentarioDocente(sessao.getComentarioDocente().trim());
        }
        if (sessao.getStatus() == null) {
            sessao.setStatus(StatusSessaoAulaEnum.PENDENTE);
        }
    }

    private void validarRegrasNegocio(SessaoAula sessao, boolean isUpdate) {
        if (sessao.getCursoId() == null || !cursoRepository.existsById(sessao.getCursoId())) {
            throw new BusinessException("Curso não encontrado para o id: " + sessao.getCursoId());
        }
        if (sessao.getOfertaDisciplinaId() == null
                || !ofertaDisciplinaRepository.existsById(sessao.getOfertaDisciplinaId())) {
            throw new BusinessException(
                    "Oferta de disciplina não encontrada para o id: " + sessao.getOfertaDisciplinaId());
        }
        if (sessao.getHorarioOfertaId() != null
                && !horarioOfertaRepository.existsById(sessao.getHorarioOfertaId())) {
            throw new BusinessException(
                    "Horário de oferta não encontrado para o id: " + sessao.getHorarioOfertaId());
        }
        if (sessao.getFaixaHorarioId() == null
                || !faixaHorarioCampusRepository.existsById(sessao.getFaixaHorarioId())) {
            throw new BusinessException(
                    "Faixa de horário do campus não encontrada para o id: " + sessao.getFaixaHorarioId());
        }
        if (sessao.getDocenteEfetivoId() == null
                || !perfilDocenteRepository.existsById(sessao.getDocenteEfetivoId())) {
            throw new BusinessException(
                    "Docente efetivo não encontrado para o id: " + sessao.getDocenteEfetivoId());
        }

        boolean duplicada = isUpdate
                ? sessaoAulaRepository
                        .existsByOfertaDisciplinaIdAndFaixaHorarioIdAndDataAulaAndExcluidoEmIsNullAndIdNot(
                                sessao.getOfertaDisciplinaId(),
                                sessao.getFaixaHorarioId(),
                                sessao.getDataAula(),
                                sessao.getId())
                : sessaoAulaRepository
                        .existsByOfertaDisciplinaIdAndFaixaHorarioIdAndDataAulaAndExcluidoEmIsNull(
                                sessao.getOfertaDisciplinaId(),
                                sessao.getFaixaHorarioId(),
                                sessao.getDataAula());

        if (duplicada) {
            throw new BusinessException(
                    "Já existe uma sessão ativa para esta oferta na mesma data e faixa horária.");
        }
    }
}

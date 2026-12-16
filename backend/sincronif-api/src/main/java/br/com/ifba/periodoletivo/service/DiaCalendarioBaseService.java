package br.com.ifba.periodoletivo.service;

import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.docente.entity.DocenteCurso;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.DocenteCursoRepository;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.TipoDiaCalendarioEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.modalidade.repository.ModalidadeEnsinoRepository;
import br.com.ifba.periodoletivo.entity.DiaCalendarioBase;
import br.com.ifba.periodoletivo.entity.PeriodoLetivo;
import br.com.ifba.periodoletivo.entity.SabadoReferencia;
import br.com.ifba.periodoletivo.repository.DiaCalendarioBaseRepository;
import br.com.ifba.periodoletivo.repository.PeriodoLetivoRepository;
import br.com.ifba.periodoletivo.repository.SabadoReferenciaRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementação das regras de negócio para DiaCalendarioBase (padrão PRG04).
 * Inclui verificação consolidada ehDiaLetivo(periodoId, data) e deduplicação
 * de sábados letivos já representados em {@code sabados_referencia}.
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class DiaCalendarioBaseService implements DiaCalendarioBaseIService {

    private final DiaCalendarioBaseRepository diaCalendarioBaseRepository;
    private final PeriodoLetivoRepository periodoLetivoRepository;
    private final ModalidadeEnsinoRepository modalidadeEnsinoRepository;
    private final SabadoReferenciaRepository sabadoReferenciaRepository;
    private final UsuarioRepository usuarioRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final DocenteCursoRepository docenteCursoRepository;
    private final CursoRepository cursoRepository;

    @Override
    public Page<DiaCalendarioBase> findAll(Pageable pageable) {
        log.info("Listando dias do calendário base paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        List<DiaCalendarioBase> todos = diaCalendarioBaseRepository.findAll();
        List<SabadoReferencia> sabados = sabadoReferenciaRepository.findAll();
        return filtrarDeduplicarEPaginar(todos, sabados, pageable);
    }

    @Override
    public Page<DiaCalendarioBase> findByPeriodoLetivoId(Long periodoLetivoId, Pageable pageable) {
        obterPeriodoLetivo(periodoLetivoId);
        log.info("Listando dias do calendário do período letivo ID: {} - página: {}, tamanho: {}",
                periodoLetivoId, pageable.getPageNumber(), pageable.getPageSize());
        List<DiaCalendarioBase> doPeriodo = diaCalendarioBaseRepository
                .findByPeriodoLetivoId(periodoLetivoId, Pageable.unpaged())
                .getContent();
        List<SabadoReferencia> sabados = sabadoReferenciaRepository
                .findByPeriodoLetivoId(periodoLetivoId, Pageable.unpaged())
                .getContent();
        return filtrarDeduplicarEPaginar(doPeriodo, sabados, pageable);
    }

    @Override
    public DiaCalendarioBase findById(Long id) {
        return diaCalendarioBaseRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Dia do calendário base não encontrado para o ID: " + id));
    }

    @Override
    public boolean ehDiaLetivo(Long periodoId, LocalDate data) {
        if (periodoId == null) {
            throw new BusinessException("O identificador do período letivo é obrigatório.");
        }
        if (data == null) {
            throw new BusinessException("A data de consulta é obrigatória.");
        }

        PeriodoLetivo periodo = obterPeriodoLetivo(periodoId);
        if (data.isBefore(periodo.getDataInicio()) || data.isAfter(periodo.getDataFim())) {
            return false;
        }

        Optional<DiaCalendarioBase> registro =
                diaCalendarioBaseRepository.findByPeriodoLetivoIdAndDataReferencia(periodoId, data);
        if (registro.isPresent()) {
            return Boolean.TRUE.equals(registro.get().getEhDiaLetivo());
        }

        DayOfWeek diaSemana = data.getDayOfWeek();
        if (diaSemana == DayOfWeek.SUNDAY) {
            return false;
        }
        if (diaSemana == DayOfWeek.SATURDAY) {
            return sabadoReferenciaRepository.existsByPeriodoLetivoIdAndDataSabado(periodoId, data);
        }

        return true;
    }

    @Override
    @Transactional
    public DiaCalendarioBase save(DiaCalendarioBase diaCalendarioBase) {
        normalizarCampos(diaCalendarioBase);
        validarReferencias(diaCalendarioBase);

        if (diaCalendarioBaseRepository.existsByPeriodoLetivoIdAndDataReferencia(
                diaCalendarioBase.getPeriodoLetivoId(), diaCalendarioBase.getDataReferencia())) {
            throw new BusinessException(
                    "Já existe um registro no calendário para a data "
                            + diaCalendarioBase.getDataReferencia() + " neste período letivo.");
        }

        log.info("Salvando dia do calendário base {} ({}) no período ID: {}",
                diaCalendarioBase.getDataReferencia(),
                diaCalendarioBase.getTipoDia(),
                diaCalendarioBase.getPeriodoLetivoId());
        return diaCalendarioBaseRepository.save(diaCalendarioBase);
    }

    @Override
    @Transactional
    public DiaCalendarioBase update(DiaCalendarioBase diaCalendarioBase) {
        DiaCalendarioBase existente = findById(diaCalendarioBase.getId());
        normalizarCampos(diaCalendarioBase);
        validarReferencias(diaCalendarioBase);

        if (diaCalendarioBaseRepository.existsByPeriodoLetivoIdAndDataReferenciaAndIdNot(
                diaCalendarioBase.getPeriodoLetivoId(),
                diaCalendarioBase.getDataReferencia(),
                diaCalendarioBase.getId())) {
            throw new BusinessException(
                    "Já existe outro registro no calendário para a data "
                            + diaCalendarioBase.getDataReferencia() + " neste período letivo.");
        }

        diaCalendarioBase.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando dia do calendário base ID: {}", diaCalendarioBase.getId());
        return diaCalendarioBaseRepository.save(diaCalendarioBase);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        DiaCalendarioBase existente = findById(id);
        log.info("Removendo dia do calendário base ID: {}", id);
        diaCalendarioBaseRepository.delete(existente);
    }

    private PeriodoLetivo obterPeriodoLetivo(Long periodoLetivoId) {
        if (periodoLetivoId == null) {
            throw new BusinessException("O identificador do período letivo é obrigatório.");
        }
        return periodoLetivoRepository.findById(periodoLetivoId)
                .orElseThrow(() -> new BusinessException(
                        "Período letivo não encontrado para o ID: " + periodoLetivoId));
    }

    private void validarReferencias(DiaCalendarioBase dia) {
        obterPeriodoLetivo(dia.getPeriodoLetivoId());
        if (dia.getModalidadeId() == null || !modalidadeEnsinoRepository.existsById(dia.getModalidadeId())) {
            throw new BusinessException(
                    "Modalidade de ensino não encontrada para o ID: " + dia.getModalidadeId());
        }
    }

    private void normalizarCampos(DiaCalendarioBase dia) {
        if (dia.getTitulo() != null) {
            dia.setTitulo(dia.getTitulo().trim());
        }
        if (dia.getDescricao() != null) {
            dia.setDescricao(dia.getDescricao().trim());
        }
        if (dia.getEhDiaLetivo() == null) {
            dia.setEhDiaLetivo(Boolean.TRUE);
        }
    }

    private Page<DiaCalendarioBase> filtrarDeduplicarEPaginar(
            List<DiaCalendarioBase> dias, List<SabadoReferencia> sabados, Pageable pageable) {
        Optional<Set<Long>> modalidadesDocenteOpt = resolverModalidadesDocenteAutenticado();

        Set<Long> diaCalendarioIdsEmSabados = new HashSet<>();
        Set<LocalDate> datasSabadosReferencia = new HashSet<>();
        for (SabadoReferencia sabado : sabados) {
            if (modalidadesDocenteOpt.isPresent()) {
                Set<Long> modalidadesPermitidas = modalidadesDocenteOpt.get();
                if (modalidadesPermitidas.isEmpty()
                        || (sabado.getModalidadeId() != null && !modalidadesPermitidas.contains(sabado.getModalidadeId()))) {
                    continue;
                }
            }
            if (sabado.getDiaCalendarioId() != null) {
                diaCalendarioIdsEmSabados.add(sabado.getDiaCalendarioId());
            }
            if (sabado.getDataSabado() != null) {
                datasSabadosReferencia.add(sabado.getDataSabado());
            }
        }

        Map<String, DiaCalendarioBase> unicos = new LinkedHashMap<>();
        dias.stream()
                .filter(dia -> {
                    if (modalidadesDocenteOpt.isEmpty()) {
                        return true;
                    }
                    Set<Long> modalidadesPermitidas = modalidadesDocenteOpt.get();
                    if (modalidadesPermitidas.isEmpty()) {
                        return false;
                    }
                    return dia.getModalidadeId() == null || modalidadesPermitidas.contains(dia.getModalidadeId());
                })
                .filter(dia -> {
                    if (dia.getTipoDia() == TipoDiaCalendarioEnum.SABADO_LETIVO) {
                        boolean jaCobertoPorId = dia.getId() != null && diaCalendarioIdsEmSabados.contains(dia.getId());
                        boolean jaCobertoPorData = dia.getDataReferencia() != null
                                && datasSabadosReferencia.contains(dia.getDataReferencia());
                        return !jaCobertoPorId && !jaCobertoPorData;
                    }
                    return true;
                })
                .sorted(Comparator
                        .comparing(DiaCalendarioBase::getDataReferencia, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(DiaCalendarioBase::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .forEach(dia -> {
                    String chave = String.valueOf(dia.getDataReferencia()) + "|"
                            + String.valueOf(dia.getTipoDia()) + "|"
                            + (dia.getTitulo() != null ? dia.getTitulo().trim().toUpperCase() : "");
                    unicos.putIfAbsent(chave, dia);
                });

        List<DiaCalendarioBase> resultado = List.copyOf(unicos.values());
        if (resultado.isEmpty()) {
            return Page.empty(pageable);
        }
        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(resultado, Pageable.unpaged(), resultado.size());
        }
        int inicio = (int) Math.min(pageable.getOffset(), resultado.size());
        int fim = Math.min(inicio + pageable.getPageSize(), resultado.size());
        return new PageImpl<>(resultado.subList(inicio, fim), pageable, resultado.size());
    }

    private Optional<Set<Long>> resolverModalidadesDocenteAutenticado() {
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
            return Optional.of(Set.of());
        }
        Set<Long> cursoIds = docenteCursoRepository.findByPerfilDocenteIdAndAtivoTrue(perfilOpt.get().getId())
                .stream()
                .map(DocenteCurso::getCursoId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (cursoIds.isEmpty()) {
            return Optional.of(Set.of());
        }
        Set<Long> modalidadeIds = cursoRepository.findAllById(cursoIds).stream()
                .map(Curso::getModalidadeId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return Optional.of(modalidadeIds);
    }
}

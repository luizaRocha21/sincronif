package br.com.ifba.faixahorario.service;

import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.TurnoEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Implementação das regras de negócio para FaixaHorarioCampus (padrão PRG04).
 * Valida horaFim posterior a horaInicio, unicidade do código e tradução de códigos SUAP.
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class FaixaHorarioCampusService implements FaixaHorarioCampusIService {

    private static final Pattern PADRAO_SUAP_COMPLETO = Pattern.compile("^[2-7]*([MVNI])([1-6]+)$");
    private static final Pattern APENAS_DIGITOS = Pattern.compile("^[1-6]+$");

    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;

    @Override
    public Page<FaixaHorarioCampus> findAll(Pageable pageable) {
        log.info("Listando faixas de horário paginadas - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return faixaHorarioCampusRepository.findAll(pageable);
    }

    @Override
    public FaixaHorarioCampus findById(Long id) {
        return faixaHorarioCampusRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Faixa de horário não encontrada para o ID: " + id));
    }

    @Override
    public FaixaHorarioCampus traduzirSuap(String codigo, TurnoEnum turno) {
        if (codigo == null || codigo.isBlank()) {
            throw new BusinessException("O código SUAP é obrigatório para tradução da faixa de horário.");
        }

        String codigoNormalizado = codigo.trim().toUpperCase();
        log.info("Traduzindo código SUAP '{}' para o turno '{}'", codigoNormalizado, turno);

        // 1. Consulta direta pelo código normalizado (ex.: codigo=N12&turno=NOTURNO)
        Optional<FaixaHorarioCampus> encontrada = (turno != null)
                ? faixaHorarioCampusRepository.findByCodigoIgnoreCaseAndTurno(codigoNormalizado, turno)
                : faixaHorarioCampusRepository.findByCodigoIgnoreCase(codigoNormalizado);

        if (encontrada.isPresent()) {
            return encontrada.get();
        }

        // 2. Código somente numérico com turno explícito (ex.: codigo=12&turno=NOTURNO -> N12)
        if (turno != null && APENAS_DIGITOS.matcher(codigoNormalizado).matches()) {
            String codigoComPrefixo = obterPrefixoTurno(turno) + codigoNormalizado;
            Optional<FaixaHorarioCampus> porPrefixo =
                    faixaHorarioCampusRepository.findByCodigoIgnoreCaseAndTurno(codigoComPrefixo, turno);
            if (porPrefixo.isPresent()) {
                return porPrefixo.get();
            }
        }

        // 3. Código SUAP completo com dias da semana (ex.: 24N12 -> N12, turno NOTURNO)
        Matcher matcher = PADRAO_SUAP_COMPLETO.matcher(codigoNormalizado);
        if (matcher.matches()) {
            char letraTurno = matcher.group(1).charAt(0);
            String tempos = matcher.group(2);
            TurnoEnum turnoCodigo = resolverTurnoPorPrefixo(letraTurno);

            if (turno != null && turno != turnoCodigo) {
                throw new BusinessException(
                        "O turno informado (" + turno + ") não corresponde ao prefixo do código SUAP '"
                                + codigoNormalizado + "' (" + turnoCodigo + ").");
            }

            String codigoFaixa = letraTurno + tempos;
            TurnoEnum turnoEfetivo = (turno != null) ? turno : turnoCodigo;

            Optional<FaixaHorarioCampus> porSuapCompleto =
                    faixaHorarioCampusRepository.findByCodigoIgnoreCaseAndTurno(codigoFaixa, turnoEfetivo);
            if (porSuapCompleto.isPresent()) {
                return porSuapCompleto.get();
            }
        }

        throw new BusinessException(
                "Faixa de horário não encontrada para o código SUAP '" + codigoNormalizado + "'"
                        + (turno != null ? " no turno " + turno : "") + ".");
    }

    @Override
    @Transactional
    public FaixaHorarioCampus save(FaixaHorarioCampus faixaHorarioCampus) {
        normalizarCampos(faixaHorarioCampus);
        validarIntervaloHorario(faixaHorarioCampus);

        if (faixaHorarioCampusRepository.existsByCodigoIgnoreCase(faixaHorarioCampus.getCodigo())) {
            throw new BusinessException(
                    "Já existe uma faixa de horário cadastrada com o código: "
                            + faixaHorarioCampus.getCodigo());
        }

        log.info("Salvando nova faixa de horário: {} ({} - {})",
                faixaHorarioCampus.getCodigo(),
                faixaHorarioCampus.getHoraInicio(),
                faixaHorarioCampus.getHoraFim());
        return faixaHorarioCampusRepository.save(faixaHorarioCampus);
    }

    @Override
    @Transactional
    public FaixaHorarioCampus update(FaixaHorarioCampus faixaHorarioCampus) {
        FaixaHorarioCampus existente = findById(faixaHorarioCampus.getId());
        normalizarCampos(faixaHorarioCampus);
        validarIntervaloHorario(faixaHorarioCampus);

        if (faixaHorarioCampusRepository.existsByCodigoIgnoreCaseAndIdNot(
                faixaHorarioCampus.getCodigo(), faixaHorarioCampus.getId())) {
            throw new BusinessException(
                    "Já existe outra faixa de horário cadastrada com o código: "
                            + faixaHorarioCampus.getCodigo());
        }

        faixaHorarioCampus.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando faixa de horário ID: {}", faixaHorarioCampus.getId());
        return faixaHorarioCampusRepository.save(faixaHorarioCampus);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        FaixaHorarioCampus existente = findById(id);
        log.info("Removendo faixa de horário ID: {}", id);
        faixaHorarioCampusRepository.delete(existente);
    }

    private void validarIntervaloHorario(FaixaHorarioCampus faixa) {
        if (faixa.getHoraInicio() == null || faixa.getHoraFim() == null) {
            throw new BusinessException("Os horários de início e término da faixa são obrigatórios.");
        }
        if (!faixa.getHoraFim().isAfter(faixa.getHoraInicio())) {
            throw new BusinessException(
                    "O horário de término (" + faixa.getHoraFim()
                            + ") deve ser posterior ao horário de início (" + faixa.getHoraInicio() + ").");
        }
    }

    private void normalizarCampos(FaixaHorarioCampus faixa) {
        if (faixa.getCodigo() != null) {
            faixa.setCodigo(faixa.getCodigo().trim().toUpperCase());
        }
        if (faixa.getDescricao() != null) {
            faixa.setDescricao(faixa.getDescricao().trim());
        }
        if (faixa.getQuantidadeTempos() == null) {
            faixa.setQuantidadeTempos(2);
        }
        if (faixa.getAtiva() == null) {
            faixa.setAtiva(Boolean.TRUE);
        }
    }

    private char obterPrefixoTurno(TurnoEnum turno) {
        return switch (turno) {
            case MATUTINO -> 'M';
            case VESPERTINO -> 'V';
            case NOTURNO -> 'N';
            case INTEGRAL -> 'I';
        };
    }

    private TurnoEnum resolverTurnoPorPrefixo(char prefixo) {
        return switch (prefixo) {
            case 'M' -> TurnoEnum.MATUTINO;
            case 'V' -> TurnoEnum.VESPERTINO;
            case 'N' -> TurnoEnum.NOTURNO;
            case 'I' -> TurnoEnum.INTEGRAL;
            default -> throw new BusinessException("Prefixo de turno SUAP inválido: " + prefixo);
        };
    }
}

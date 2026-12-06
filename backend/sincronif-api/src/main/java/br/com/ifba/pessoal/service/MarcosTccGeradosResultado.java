package br.com.ifba.pessoal.service;

import br.com.ifba.pessoal.entity.EventoPessoal;

import java.time.LocalDate;
import java.util.List;

/**
 * Resultado de domínio da geração de marcos de TCC na agenda pessoal (Camada 4),
 * convertido para DTO na camada de controle via {@code ObjectMapperUtil}.
 *
 * @author Equipe SincronIF
 */
public record MarcosTccGeradosResultado(
        Long periodoLetivoId,
        String periodoLetivoCodigo,
        LocalDate dataInicioPeriodo,
        LocalDate dataFimPeriodo,
        LocalDate dataDefesaReferencia,
        int totalCriados,
        int totalAtualizados,
        int totalMantidos,
        List<EventoPessoal> marcos
) {
}

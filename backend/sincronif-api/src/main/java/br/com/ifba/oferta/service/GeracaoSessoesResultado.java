package br.com.ifba.oferta.service;

import br.com.ifba.sessaoaula.entity.SessaoAula;

import java.util.List;

/**
 * Resultado de domínio da operação de geração de sessões de aula de uma oferta de disciplina.
 *
 * @author Equipe SincronIF
 */
public record GeracaoSessoesResultado(
        Long ofertaId,
        Long periodoLetivoId,
        int totalSessoesIgnoradasExistentes,
        List<SessaoAula> sessoesGeradas
) {
}

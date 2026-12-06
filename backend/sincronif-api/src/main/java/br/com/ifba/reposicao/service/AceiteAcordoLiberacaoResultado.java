package br.com.ifba.reposicao.service;

import br.com.ifba.reposicao.entity.AcordoLiberacao;
import br.com.ifba.reposicao.entity.SolicitacaoReposicao;
import br.com.ifba.sessaoaula.entity.SessaoAula;

import java.util.List;

/**
 * Resultado interno do aceite transacional de um {@link AcordoLiberacao}, agregando
 * o acordo aprovado, a solicitação vinculada (opcional), a {@link SessaoAula} gerada
 * do tipo {@code REPOSICAO} e o resumo das notificações enviadas aos envolvidos.
 *
 * @author Equipe SincronIF
 */
public record AceiteAcordoLiberacaoResultado(
        AcordoLiberacao acordoAtualizado,
        SolicitacaoReposicao solicitacaoAtualizada,
        SessaoAula sessaoGerada,
        List<Long> usuariosNotificadosIds,
        int totalPushEnviados
) {
}

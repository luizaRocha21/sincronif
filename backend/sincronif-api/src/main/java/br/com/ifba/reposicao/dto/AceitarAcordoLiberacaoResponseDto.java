package br.com.ifba.reposicao.dto;

import br.com.ifba.sessaoaula.dto.SessaoAulaGetResponseDto;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO de resposta para o aceite transacional de {@code AcordoLiberacao}, retornando
 * o acordo aprovado, a solicitação vinculada (quando houver), a {@code SessaoAula}
 * gerada do tipo {@code REPOSICAO} e o resumo de notificações disparadas.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AceitarAcordoLiberacaoResponseDto {

    @JsonProperty("acordo")
    private AcordoLiberacaoGetResponseDto acordo;

    @JsonProperty("solicitacao_reposicao")
    private SolicitacaoReposicaoGetResponseDto solicitacaoReposicao;

    @JsonProperty("sessao_gerada")
    private SessaoAulaGetResponseDto sessaoGerada;

    @JsonProperty("total_usuarios_notificados")
    private Integer totalUsuariosNotificados;

    @JsonProperty("total_push_enviados")
    private Integer totalPushEnviados;

    @JsonProperty("usuarios_notificados_ids")
    private List<Long> usuariosNotificadosIds;
}

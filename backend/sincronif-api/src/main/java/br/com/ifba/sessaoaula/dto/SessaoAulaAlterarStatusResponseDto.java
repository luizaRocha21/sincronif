package br.com.ifba.sessaoaula.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO de resposta da alteração de status de SessaoAula, incluindo o impacto do
 * recálculo em cascata (RF12) sobre os alertas de deslocamento das demais sessões do dia.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SessaoAulaAlterarStatusResponseDto {

    @JsonProperty("sessao")
    private SessaoAulaGetResponseDto sessao;

    @JsonProperty("recalculo_cascata_executado")
    private Boolean recalculoCascataExecutado;

    @JsonProperty("total_alertas_atualizados_no_dia")
    private Integer totalAlertasAtualizadosNoDia;

    @JsonProperty("alertas_atualizados")
    private List<AlertaDeslocamentoGetResponseDto> alertasAtualizados;
}

package br.com.ifba.negociacao.dto;

import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusNegociacaoConflitoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição para conclusão transacional de uma {@code NegociacaoConflito}
 * ({@code POST /negociacoes-conflito/{id}/concluir}), atualizando atomicamente o status
 * (e eventuais datas/faixas remarcadas) do evento principal e do evento conflitante.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ConcluirNegociacaoRequestDto {

    @JsonProperty("status_final_negociacao")
    @NotNull(message = "O status final da negociação é obrigatório (ACORDO_ESTABELECIDO, RESOLVIDA ou ENCERRADA_SEM_ACORDO).")
    private StatusNegociacaoConflitoEnum statusFinalNegociacao;

    @JsonProperty("status_evento_principal")
    @NotNull(message = "O novo status do evento principal é obrigatório.")
    private StatusEventoAcademicoEnum statusEventoPrincipal;

    @JsonProperty("nova_data_evento_principal")
    private LocalDate novaDataEventoPrincipal;

    @JsonProperty("nova_faixa_horario_evento_principal_id")
    private Long novaFaixaHorarioEventoPrincipalId;

    @JsonProperty("status_evento_conflitante")
    private StatusEventoAcademicoEnum statusEventoConflitante;

    @JsonProperty("nova_data_evento_conflitante")
    private LocalDate novaDataEventoConflitante;

    @JsonProperty("nova_faixa_horario_evento_conflitante_id")
    private Long novaFaixaHorarioEventoConflitanteId;

    @JsonProperty("parecer_conclusao")
    private String parecerConclusao;
}

package br.com.ifba.negociacao.dto;

import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de resposta da conclusão transacional de {@code NegociacaoConflito},
 * refletindo o estado final da negociação e dos eventos atualizados.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ConcluirNegociacaoResponseDto {

    @JsonProperty("negociacao")
    private NegociacaoConflitoGetResponseDto negociacao;

    @JsonProperty("evento_principal_id")
    private Long eventoPrincipalId;

    @JsonProperty("status_evento_principal")
    private StatusEventoAcademicoEnum statusEventoPrincipal;

    @JsonProperty("data_evento_principal")
    private LocalDate dataEventoPrincipal;

    @JsonProperty("evento_conflitante_id")
    private Long eventoConflitanteId;

    @JsonProperty("status_evento_conflitante")
    private StatusEventoAcademicoEnum statusEventoConflitante;

    @JsonProperty("data_evento_conflitante")
    private LocalDate dataEventoConflitante;

    @JsonProperty("mensagem_encerramento")
    private MensagemNegociacaoGetResponseDto mensagemEncerramento;
}

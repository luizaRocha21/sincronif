package br.com.ifba.negociacao.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição para registro de mensagem/proposta na thread de negociação
 * ({@code POST /negociacoes-conflito/{id}/mensagens}).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MensagemNegociacaoPostRequestDto {

    @JsonProperty("conteudo")
    @NotBlank(message = "O conteúdo da mensagem de negociação é obrigatório.")
    private String conteudo;

    @JsonProperty("data_proposta_alternativa")
    private LocalDate dataPropostaAlternativa;

    @JsonProperty("eh_proposta_oficial")
    private Boolean ehPropostaOficial = Boolean.FALSE;
}

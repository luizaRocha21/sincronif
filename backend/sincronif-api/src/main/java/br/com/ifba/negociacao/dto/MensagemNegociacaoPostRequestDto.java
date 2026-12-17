package br.com.ifba.negociacao.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
    @JsonAlias({"mensagem", "texto"})
    @NotBlank(message = "O conteúdo da mensagem de negociação é obrigatório.")
    @Size(max = 4000, message = "O conteúdo da mensagem deve ter no máximo 4000 caracteres.")
    private String conteudo;

    @JsonProperty("data_proposta_alternativa")
    @JsonAlias({"dataProposta", "dataPropostaAlternativa", "data_proposta"})
    private LocalDate dataPropostaAlternativa;

    @JsonProperty("faixaHorarioPropostaId")
    @JsonAlias({"faixa_horario_proposta_id"})
    private Long faixaHorarioPropostaId;

    @JsonProperty("eh_proposta_oficial")
    @JsonAlias({"ehPropostaOficial"})
    private Boolean ehPropostaOficial = Boolean.FALSE;
}

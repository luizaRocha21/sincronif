package br.com.ifba.negociacao.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * DTO de resposta para mensagens da thread de NegociacaoConflito.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MensagemNegociacaoGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("negociacao_conflito_id")
    private Long negociacaoConflitoId;

    @JsonProperty("autor_usuario_id")
    private Long autorUsuarioId;

    @JsonProperty("conteudo")
    private String conteudo;

    @JsonProperty("data_proposta_alternativa")
    private LocalDate dataPropostaAlternativa;

    @JsonProperty("eh_proposta_oficial")
    private Boolean ehPropostaOficial;

    @JsonProperty("criado_em")
    private OffsetDateTime criadoEm;

    @JsonProperty("autorNome")
    private String autorNome;

    @JsonProperty("faixaHorarioPropostaId")
    private Long faixaHorarioPropostaId;

    @JsonProperty("faixaHorarioPropostaCodigo")
    private String faixaHorarioPropostaCodigo;
}

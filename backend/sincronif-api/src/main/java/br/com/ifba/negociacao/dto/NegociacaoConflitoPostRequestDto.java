package br.com.ifba.negociacao.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição para abertura de thread de NegociacaoConflito
 * ({@code POST /negociacoes-conflito/save}).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class NegociacaoConflitoPostRequestDto {

    @JsonProperty("curso_id")
    @NotNull(message = "O identificador do curso é obrigatório.")
    private Long cursoId;

    @JsonProperty("turma_base_id")
    private Long turmaBaseId;

    @JsonProperty("evento_principal_id")
    @NotNull(message = "O identificador do evento principal é obrigatório.")
    private Long eventoPrincipalId;

    @JsonProperty("evento_conflitante_id")
    private Long eventoConflitanteId;

    @JsonProperty("mediador_usuario_id")
    private Long mediadorUsuarioId;

    @JsonProperty("data_conflito")
    @NotNull(message = "A data do conflito é obrigatória.")
    private LocalDate dataConflito;

    @JsonProperty("nova_data_proposta")
    private LocalDate novaDataProposta;

    @JsonProperty("motivo_conflito")
    @NotBlank(message = "O motivo do conflito é obrigatório.")
    private String motivoConflito;
}

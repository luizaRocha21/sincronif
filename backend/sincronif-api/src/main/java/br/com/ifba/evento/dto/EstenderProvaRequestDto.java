package br.com.ifba.evento.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para extensão de duração de prova (+20 ou +30 minutos)
 * em {@code POST /eventos-academicos/{id}/estender-prova}.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class EstenderProvaRequestDto {

    @JsonProperty("minutos_extensao")
    @NotNull(message = "A quantidade de minutos de extensão é obrigatória (20 ou 30).")
    private Integer minutosExtensao;

    @JsonProperty("justificativa")
    @Size(max = 500, message = "A justificativa deve ter no máximo 500 caracteres.")
    private String justificativa;
}

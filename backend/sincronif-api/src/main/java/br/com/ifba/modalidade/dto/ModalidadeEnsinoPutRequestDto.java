package br.com.ifba.modalidade.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para atualização de modalidade de ensino existente (@NotNull id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ModalidadeEnsinoPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador (id) da modalidade de ensino é obrigatório para atualização.")
    private Long id;

    @JsonProperty("codigo")
    @NotBlank(message = "O código da modalidade de ensino é obrigatório.")
    @Size(min = 2, max = 40, message = "O código deve ter entre 2 e 40 caracteres.")
    private String codigo;

    @JsonProperty("nome")
    @NotBlank(message = "O nome da modalidade de ensino é obrigatório.")
    @Size(min = 3, max = 120, message = "O nome deve ter entre 3 e 120 caracteres.")
    private String nome;

    @JsonProperty("nivelEnsino")
    @NotBlank(message = "O nível de ensino é obrigatório.")
    @Size(min = 3, max = 60, message = "O nível de ensino deve ter entre 3 e 60 caracteres.")
    private String nivelEnsino;

    @JsonProperty("regimePadrao")
    @NotBlank(message = "O regime padrão é obrigatório.")
    @Size(max = 40, message = "O regime padrão deve ter no máximo 40 caracteres.")
    private String regimePadrao;

    @JsonProperty("ativa")
    @NotNull(message = "O status ativa/inativa da modalidade de ensino é obrigatório.")
    private Boolean ativa;
}

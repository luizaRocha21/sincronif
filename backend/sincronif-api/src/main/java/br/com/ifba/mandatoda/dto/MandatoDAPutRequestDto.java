package br.com.ifba.mandatoda.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição para atualização de mandato do Diretório Acadêmico (@NotNull id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MandatoDAPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador (id) do mandato do DA é obrigatório para atualização.")
    private Long id;

    @JsonProperty("perfilEstudanteId")
    @NotNull(message = "O identificador do perfil estudantil é obrigatório.")
    private Long perfilEstudanteId;

    @JsonProperty("cursoId")
    @NotNull(message = "O identificador do curso é obrigatório.")
    private Long cursoId;

    @JsonProperty("nomeGestao")
    @NotBlank(message = "O nome da gestão do DA é obrigatório.")
    @Size(min = 3, max = 120, message = "O nome da gestão deve ter entre 3 e 120 caracteres.")
    private String nomeGestao;

    @JsonProperty("cargo")
    @NotBlank(message = "O cargo no Diretório Acadêmico é obrigatório.")
    @Size(min = 2, max = 80, message = "O cargo deve ter entre 2 e 80 caracteres.")
    private String cargo;

    @JsonProperty("dataInicio")
    @NotNull(message = "A data de início do mandato é obrigatória.")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataInicio;

    @JsonProperty("dataFim")
    @NotNull(message = "A data de término do mandato é obrigatória.")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataFim;

    @JsonProperty("ativo")
    @NotNull(message = "O status ativo/inativo do mandato é obrigatório.")
    private Boolean ativo;
}

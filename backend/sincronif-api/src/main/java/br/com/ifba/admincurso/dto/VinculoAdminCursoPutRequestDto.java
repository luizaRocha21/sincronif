package br.com.ifba.admincurso.dto;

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
 * DTO de requisição para atualização de vínculo de administrador de curso (@NotNull id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class VinculoAdminCursoPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador (id) do vínculo de administrador é obrigatório para atualização.")
    private Long id;

    @JsonProperty("usuarioId")
    @NotNull(message = "O identificador do usuário é obrigatório.")
    private Long usuarioId;

    @JsonProperty("cursoId")
    @NotNull(message = "O identificador do curso é obrigatório.")
    private Long cursoId;

    @JsonProperty("cargo")
    @NotBlank(message = "O cargo administrativo é obrigatório.")
    @Size(max = 80, message = "O cargo deve ter no máximo 80 caracteres.")
    private String cargo;

    @JsonProperty("portariaDesignacao")
    @Size(max = 80, message = "A portaria de designação deve ter no máximo 80 caracteres.")
    private String portariaDesignacao;

    @JsonProperty("dataInicio")
    @NotNull(message = "A data de início do vínculo é obrigatória.")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataInicio;

    @JsonProperty("dataFim")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataFim;

    @JsonProperty("ativo")
    @NotNull(message = "O status ativo/inativo do vínculo é obrigatório.")
    private Boolean ativo;
}

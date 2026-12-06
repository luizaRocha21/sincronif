package br.com.ifba.admincurso.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição para criação de vínculo de administrador de curso (sem id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class VinculoAdminCursoPostRequestDto {

    @JsonProperty("usuarioId")
    @NotNull(message = "O identificador do usuário é obrigatório.")
    private Long usuarioId;

    @JsonProperty("cursoId")
    @NotNull(message = "O identificador do curso é obrigatório.")
    private Long cursoId;

    @JsonProperty("cargo")
    @Size(max = 80, message = "O cargo deve ter no máximo 80 caracteres.")
    private String cargo = "COORDENADOR_CURSO";

    @JsonProperty("portariaDesignacao")
    @Size(max = 80, message = "A portaria de designação deve ter no máximo 80 caracteres.")
    private String portariaDesignacao;

    @JsonProperty("dataInicio")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataInicio = LocalDate.now();

    @JsonProperty("dataFim")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataFim;

    @JsonProperty("ativo")
    private Boolean ativo = Boolean.TRUE;
}

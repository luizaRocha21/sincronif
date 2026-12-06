package br.com.ifba.turmabase.dto;

import br.com.ifba.infrastructure.enums.TurnoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para atualização de turma base existente (@NotNull id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class TurmaBasePutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador (id) da turma base é obrigatório para atualização.")
    private Long id;

    @JsonProperty("cursoId")
    @NotNull(message = "O identificador do curso é obrigatório.")
    private Long cursoId;

    @JsonProperty("periodoLetivoId")
    @NotNull(message = "O identificador do período letivo é obrigatório.")
    private Long periodoLetivoId;

    @JsonProperty("codigo")
    @NotBlank(message = "O código da turma base é obrigatório.")
    @Size(min = 2, max = 40, message = "O código da turma base deve ter entre 2 e 40 caracteres.")
    private String codigo;

    @JsonProperty("nome")
    @NotBlank(message = "O nome da turma base é obrigatório.")
    @Size(min = 3, max = 120, message = "O nome da turma base deve ter entre 3 e 120 caracteres.")
    private String nome;

    @JsonProperty("semestreReferencia")
    @NotNull(message = "O semestre de referência é obrigatório.")
    @Min(value = 1, message = "O semestre de referência deve ser no mínimo 1.")
    private Integer semestreReferencia;

    @JsonProperty("turno")
    @NotNull(message = "O turno da turma base é obrigatório.")
    private TurnoEnum turno;

    @JsonProperty("salaPadrao")
    @Size(max = 60, message = "A sala padrão deve ter no máximo 60 caracteres.")
    private String salaPadrao;

    @JsonProperty("ativa")
    @NotNull(message = "O status ativa/inativa da turma base é obrigatório.")
    private Boolean ativa;
}

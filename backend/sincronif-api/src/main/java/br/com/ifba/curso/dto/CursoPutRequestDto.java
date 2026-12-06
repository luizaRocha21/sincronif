package br.com.ifba.curso.dto;

import br.com.ifba.infrastructure.enums.TurnoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para atualização de curso existente (@NotNull id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CursoPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador (id) do curso é obrigatório para atualização.")
    private Long id;

    @JsonProperty("modalidadeId")
    @NotNull(message = "O identificador da modalidade de ensino é obrigatório.")
    private Long modalidadeId;

    @JsonProperty("codigo")
    @NotBlank(message = "O código do curso é obrigatório.")
    @Size(min = 2, max = 30, message = "O código do curso deve ter entre 2 e 30 caracteres.")
    private String codigo;

    @JsonProperty("sigla")
    @NotBlank(message = "A sigla do curso é obrigatória.")
    @Size(min = 2, max = 20, message = "A sigla do curso deve ter entre 2 e 20 caracteres.")
    private String sigla;

    @JsonProperty("nome")
    @NotBlank(message = "O nome do curso é obrigatório.")
    @Size(min = 3, max = 160, message = "O nome do curso deve ter entre 3 e 160 caracteres.")
    private String nome;

    @JsonProperty("turnoPadrao")
    @NotNull(message = "O turno padrão do curso é obrigatório.")
    private TurnoEnum turnoPadrao;

    @JsonProperty("totalPeriodos")
    @NotNull(message = "O total de períodos é obrigatório.")
    @Min(value = 1, message = "O total de períodos deve ser no mínimo 1.")
    private Integer totalPeriodos;

    @JsonProperty("cargaHorariaTotal")
    @NotNull(message = "A carga horária total é obrigatória.")
    @Min(value = 1, message = "A carga horária total deve ser maior que zero.")
    private Integer cargaHorariaTotal;

    @JsonProperty("cargaHorariaEstagio")
    @NotNull(message = "A carga horária de estágio é obrigatória.")
    @Min(value = 0, message = "A carga horária de estágio não pode ser negativa.")
    private Integer cargaHorariaEstagio;

    @JsonProperty("cargaHorariaAtividadesComplementares")
    @NotNull(message = "A carga horária de atividades complementares é obrigatória.")
    @Min(value = 0, message = "A carga horária de atividades complementares não pode ser negativa.")
    private Integer cargaHorariaAtividadesComplementares;

    @JsonProperty("exigeTcc")
    @NotNull(message = "O indicador de exigência de TCC é obrigatório.")
    private Boolean exigeTcc;

    @JsonProperty("corTemaHex")
    @NotBlank(message = "A cor do tema é obrigatória.")
    @Pattern(
            regexp = "^#[0-9A-Fa-f]{6}$",
            message = "A cor do tema deve estar no formato hexadecimal #RRGGBB."
    )
    private String corTemaHex;

    @JsonProperty("ativo")
    @NotNull(message = "O status ativo/inativo do curso é obrigatório.")
    private Boolean ativo;
}

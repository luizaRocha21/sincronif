package br.com.ifba.matricula.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição JSON para importação em lote de matrículas via conteúdo CSV
 * com colunas diario_suap,matricula_suap,nome,email (POST /matriculas/importar-lote).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ImportacaoLoteMatriculaRequestDto {

    @JsonProperty("csv_conteudo")
    @NotBlank(message = "O conteúdo CSV é obrigatório para importação em lote.")
    @Size(max = 2_097_152, message = "O conteúdo CSV excede o limite máximo de 2 MB.")
    private String csvConteudo;
}

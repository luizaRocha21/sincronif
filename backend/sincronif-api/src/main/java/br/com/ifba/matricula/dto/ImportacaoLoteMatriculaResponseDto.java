package br.com.ifba.matricula.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de resposta resumida da importação transacional em lote de matrículas via CSV SUAP.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ImportacaoLoteMatriculaResponseDto {

    @JsonProperty("total_linhas_processadas")
    private Integer totalLinhasProcessadas;

    @JsonProperty("total_matriculas_criadas")
    private Integer totalMatriculasCriadas;

    @JsonProperty("total_matriculas_ja_existentes")
    private Integer totalMatriculasJaExistentes;

    @JsonProperty("total_usuarios_provisionados")
    private Integer totalUsuariosProvisionados;

    @JsonProperty("total_perfis_estudante_provisionados")
    private Integer totalPerfisEstudanteProvisionados;
}

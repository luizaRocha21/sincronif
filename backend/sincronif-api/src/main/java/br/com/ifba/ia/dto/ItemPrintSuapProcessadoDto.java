package br.com.ifba.ia.dto;

import br.com.ifba.infrastructure.enums.OrigemMatriculaEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO representando cada diário/disciplina extraído de um print do SUAP e o resultado
 * de seu vínculo a uma matrícula oficial ou {@code PRINT_SUAP_LOCAL} mesclável (RF07).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ItemPrintSuapProcessadoDto {

    @JsonProperty("diario_suap")
    private String diarioSuap;

    @JsonProperty("codigo_disciplina")
    private String codigoDisciplina;

    @JsonProperty("nome_disciplina")
    private String nomeDisciplina;

    @JsonProperty("sala")
    private String sala;

    @JsonProperty("docente_detectado")
    private String docenteDetectado;

    @JsonProperty("tipo_registro")
    private String tipoRegistro;

    @JsonProperty("mesclavel")
    private Boolean mesclavel;

    @JsonProperty("matricula_id")
    private Long matriculaId;

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("origem_matricula")
    private OrigemMatriculaEnum origemMatricula;

    @JsonProperty("horarios_resolvidos")
    private List<HorarioFaixaResolvidaDto> horariosResolvidos = new ArrayList<>();

    @JsonProperty("codigos_nao_reconhecidos")
    private List<String> codigosNaoReconhecidos = new ArrayList<>();
}

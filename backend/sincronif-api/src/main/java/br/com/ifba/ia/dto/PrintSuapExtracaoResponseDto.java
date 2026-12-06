package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO de resposta da extração de grade horária por print do SUAP (RF07), consolidando
 * as matrículas oficiais criadas/reutilizadas, registros {@code PRINT_SUAP_LOCAL} mescláveis
 * e horários resolvidos contra {@code FaixaHorarioCampus}.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PrintSuapExtracaoResponseDto {

    @JsonProperty("perfil_estudante_id")
    private Long perfilEstudanteId;

    @JsonProperty("matricula_suap_estudante")
    private String matriculaSuapEstudante;

    @JsonProperty("periodo_letivo_detectado")
    private String periodoLetivoDetectado;

    @JsonProperty("storage_bucket")
    private String storageBucket;

    @JsonProperty("storage_object_path")
    private String storageObjectPath;

    @JsonProperty("url_assinada_print")
    private String urlAssinadaPrint;

    @JsonProperty("total_diarios_extraidos")
    private int totalDiariosExtraidos;

    @JsonProperty("total_matriculas_oficiais_criadas")
    private int totalMatriculasOficiaisCriadas;

    @JsonProperty("total_matriculas_oficiais_ja_existentes")
    private int totalMatriculasOficiaisJaExistentes;

    @JsonProperty("total_matriculas_locais_criadas")
    private int totalMatriculasLocaisCriadas;

    @JsonProperty("total_matriculas_locais_mescladas")
    private int totalMatriculasLocaisMescladas;

    @JsonProperty("itens")
    private List<ItemPrintSuapProcessadoDto> itens = new ArrayList<>();

    @JsonProperty("avisos")
    private List<String> avisos = new ArrayList<>();
}

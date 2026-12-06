package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO de resposta editável retornado pela extração assistida por IA de PDF de calendário
 * acadêmico (RF05), contendo metadados do arquivo no Supabase Storage, URL assinada e
 * dados estruturados para revisão humana antes da publicação na Camada 1.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CalendarioPdfExtracaoResponseDto {

    @JsonProperty("modalidade_id")
    private Long modalidadeId;

    @JsonProperty("storage_bucket")
    private String storageBucket;

    @JsonProperty("storage_object_path")
    private String storageObjectPath;

    @JsonProperty("url_assinada_pdf")
    private String urlAssinadaPdf;

    @JsonProperty("url_assinada_expira_em_segundos")
    private Integer urlAssinadaExpiraEmSegundos;

    @JsonProperty("publicado_camada_1")
    private Boolean publicadoCamada1 = Boolean.FALSE;

    @JsonProperty("periodo_letivo")
    private PeriodoLetivoExtraidoDto periodoLetivo;

    @JsonProperty("feriados")
    private List<DiaCalendarioExtraidoDto> feriados = new ArrayList<>();

    @JsonProperty("recessos")
    private List<DiaCalendarioExtraidoDto> recessos = new ArrayList<>();

    @JsonProperty("outros_eventos_institucionais")
    private List<DiaCalendarioExtraidoDto> outrosEventosInstitucionais = new ArrayList<>();

    @JsonProperty("sabados_letivos")
    private List<SabadoReferenciaExtraidoDto> sabadosLetivos = new ArrayList<>();

    @JsonProperty("avisos_revisao")
    private List<String> avisosRevisao = new ArrayList<>();
}

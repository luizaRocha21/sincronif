package br.com.ifba.motorconflito.dto;

import br.com.ifba.infrastructure.enums.SeveridadeConflitoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * DTO de resposta consolidada da análise determinística de conflitos de um evento acadêmico.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DeteccaoConflitoResponseDto {

    @JsonProperty("evento_id")
    private Long eventoId;

    @JsonProperty("data_evento")
    private LocalDate dataEvento;

    @JsonProperty("modalidade_codigo")
    private String modalidadeCodigo;

    @JsonProperty("possui_conflito")
    private Boolean possuiConflito;

    @JsonProperty("severidade_maxima")
    private SeveridadeConflitoEnum severidadeMaxima;

    @JsonProperty("total_conflitos_criticos")
    private Integer totalConflitosCriticos;

    @JsonProperty("total_conflitos_moderados")
    private Integer totalConflitosModerados;

    @JsonProperty("disponivel_docente_multicurso")
    private Boolean disponivelDocenteMultiCurso;

    @JsonProperty("disponivel_docente_camada_4")
    private Boolean disponivelDocenteCamada4;

    @JsonProperty("possui_alerta_napne")
    private Boolean possuiAlertaNapne;

    @JsonProperty("qtd_estudantes_napne")
    private Integer qtdEstudantesNapne;

    @JsonProperty("conflitos")
    private List<ItemConflitoDetectadoDto> conflitos;
}

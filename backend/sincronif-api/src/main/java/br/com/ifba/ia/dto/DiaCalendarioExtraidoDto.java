package br.com.ifba.ia.dto;

import br.com.ifba.infrastructure.enums.TipoDiaCalendarioEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO editável representando um dia especial (feriado, ponto facultativo, recesso,
 * conselho de classe ou evento institucional) extraído do PDF de calendário (RF05).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DiaCalendarioExtraidoDto {

    @JsonProperty("data_referencia")
    private LocalDate dataReferencia;

    @JsonProperty("tipo_dia")
    private TipoDiaCalendarioEnum tipoDia;

    @JsonProperty("titulo")
    private String titulo;

    @JsonProperty("descricao")
    private String descricao;

    @JsonProperty("eh_dia_letivo")
    private Boolean ehDiaLetivo;
}

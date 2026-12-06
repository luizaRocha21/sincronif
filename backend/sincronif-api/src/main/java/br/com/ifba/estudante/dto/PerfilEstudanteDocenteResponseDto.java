package br.com.ifba.estudante.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO resumido para consultas docentes em conformidade com a LGPD (minimização de dados).
 * Omite cidadeResidencia, horarioSaidaCasa, meioTransporte, transporte intermunicipal,
 * tempoMedioDeslocamentoMin, acompanhamentoNapne e janelasEstudoJson.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PerfilEstudanteDocenteResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("usuarioId")
    private Long usuarioId;

    @JsonProperty("cursoId")
    private Long cursoId;

    @JsonProperty("turmaBaseId")
    private Long turmaBaseId;

    @JsonProperty("matriculaSuap")
    private String matriculaSuap;

    @JsonProperty("semestreIngresso")
    private String semestreIngresso;

    @JsonProperty("semestreAtual")
    private Integer semestreAtual;

    @JsonProperty("ehRepresentanteTurma")
    private Boolean ehRepresentanteTurma;

    @JsonProperty("ativo")
    private Boolean ativo;
}

package br.com.ifba.docente.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

/**
 * DTO com dados de deslocamento de um estudante matriculado em uma oferta ou sessão do docente.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AlunoHorarioDeslocamentoDto {

    @JsonProperty("perfilEstudanteId")
    private Long perfilEstudanteId;

    @JsonProperty("usuarioId")
    private Long usuarioId;

    @JsonProperty("nome")
    private String nome;

    @JsonProperty("cidadeResidencia")
    private String cidadeResidencia;

    @JsonProperty("horarioSaidaCasa")
    private LocalTime horarioSaidaCasa;

    @JsonProperty("tempoMedioDeslocamentoMin")
    private Integer tempoMedioDeslocamentoMin;

    @JsonProperty("meioTransporte")
    private String meioTransporte;

    @JsonProperty("utilizaTransporteIntermunicipal")
    private Boolean utilizaTransporteIntermunicipal;

    @JsonProperty("aulaUnicaHoje")
    private Boolean aulaUnicaHoje;
}

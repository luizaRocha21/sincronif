package br.com.ifba.estudante.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;
import java.time.OffsetDateTime;

/**
 * DTO completo de resposta para o próprio estudante ou gestão autorizada (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PerfilEstudanteGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("usuarioId")
    private Long usuarioId;

    @JsonProperty("cursoId")
    private Long cursoId;

    @JsonProperty("cursoSigla")
    private String cursoSigla;

    @JsonProperty("cursoNome")
    private String cursoNome;

    @JsonProperty("turmaBaseId")
    private Long turmaBaseId;

    @JsonProperty("matriculaSuap")
    private String matriculaSuap;

    @JsonProperty("semestreIngresso")
    private String semestreIngresso;

    @JsonProperty("semestreAtual")
    private Integer semestreAtual;

    @JsonProperty("cidadeResidencia")
    private String cidadeResidencia;

    @JsonProperty("utilizaTransporteIntermunicipal")
    private Boolean utilizaTransporteIntermunicipal;

    @JsonProperty("tempoMedioDeslocamentoMin")
    private Integer tempoMedioDeslocamentoMin;

    @JsonProperty("horarioSaidaCasa")
    @JsonFormat(pattern = "HH:mm:ss")
    private LocalTime horarioSaidaCasa;

    @JsonProperty("meioTransporte")
    private String meioTransporte;

    @JsonProperty("acompanhamentoNapne")
    private Boolean acompanhamentoNapne;

    @JsonProperty("janelasEstudoJson")
    private String janelasEstudoJson;

    @JsonProperty("ehRepresentanteTurma")
    private Boolean ehRepresentanteTurma;

    @JsonProperty("ativo")
    private Boolean ativo;

    @JsonProperty("criadoEm")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizadoEm")
    private OffsetDateTime atualizadoEm;
}

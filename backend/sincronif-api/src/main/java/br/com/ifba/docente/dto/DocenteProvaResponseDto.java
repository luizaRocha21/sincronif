package br.com.ifba.docente.dto;

import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * DTO de resposta para provas e avaliações gerenciadas pelo docente, incluindo a lista
 * em tempo real de {@code conflitosDetectados} para abertura imediata de mediação.
 *
 * @author Equipe SincronIF
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DocenteProvaResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("cursoId")
    private Long cursoId;

    @JsonProperty("ofertaDisciplinaId")
    private Long ofertaDisciplinaId;

    @JsonProperty("turmaBaseId")
    private Long turmaBaseId;

    @JsonProperty("criadoPorUsuarioId")
    private Long criadoPorUsuarioId;

    @JsonProperty("camada")
    private CamadaEventoEnum camada;

    @JsonProperty("tipoEvento")
    private TipoEventoAcademicoEnum tipoEvento;

    @JsonProperty("status")
    private StatusEventoAcademicoEnum status;

    @JsonProperty("titulo")
    private String titulo;

    @JsonProperty("descricao")
    private String descricao;

    @JsonProperty("dataEvento")
    private LocalDate dataEvento;

    @JsonProperty("faixaHorarioId")
    private Long faixaHorarioId;

    @JsonProperty("faixaHorarioCodigo")
    private String faixaHorarioCodigo;

    @JsonProperty("horaInicio")
    private LocalTime horaInicio;

    @JsonProperty("horaFim")
    private LocalTime horaFim;

    @JsonProperty("pesoNota")
    private BigDecimal pesoNota;

    @JsonProperty("localEvento")
    private String localEvento;

    @JsonProperty("impactaOutrosHorarios")
    private Boolean impactaOutrosHorarios;

    @JsonProperty("minutosExtensaoProva")
    private Integer minutosExtensaoProva;

    @JsonProperty("possuiConflitoDetectado")
    private Boolean possuiConflitoDetectado;

    @JsonProperty("disciplinaCodigo")
    private String disciplinaCodigo;

    @JsonProperty("disciplinaNome")
    private String disciplinaNome;

    @JsonProperty("docenteNome")
    private String docenteNome;

    @JsonProperty("conflitosDetectados")
    private List<ConflitoProvaDetectadoDto> conflitosDetectados;
}

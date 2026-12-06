package br.com.ifba.motorconflito.dto;

import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição para simulação/detecção determinística de conflitos antes da persistência
 * de um {@code EventoAcademico} ({@code POST /motor-conflito/detectar}).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DetectarConflitoRequestDto {

    @JsonProperty("evento_id")
    private Long id;

    @JsonProperty("curso_id")
    private Long cursoId;

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("turma_base_id")
    private Long turmaBaseId;

    @JsonProperty("camada")
    @NotNull(message = "A camada do evento é obrigatória (GERAL_CAMPUS, GERAL_CURSO ou DISCIPLINA).")
    private CamadaEventoEnum camada;

    @JsonProperty("tipo_evento")
    @NotNull(message = "O tipo do evento acadêmico é obrigatório.")
    private TipoEventoAcademicoEnum tipoEvento;

    @JsonProperty("status")
    private StatusEventoAcademicoEnum status = StatusEventoAcademicoEnum.PREVISTO;

    @JsonProperty("titulo")
    @NotBlank(message = "O título do evento é obrigatório.")
    @Size(max = 180, message = "O título do evento deve ter no máximo 180 caracteres.")
    private String titulo;

    @JsonProperty("data_evento")
    @NotNull(message = "A data do evento é obrigatória.")
    private LocalDate dataEvento;

    @JsonProperty("faixa_horario_id")
    private Long faixaHorarioId;

    @JsonProperty("impacta_outros_horarios")
    private Boolean impactaOutrosHorarios = Boolean.FALSE;
}

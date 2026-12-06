package br.com.ifba.evento.dto;

import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO de requisição para atualização de EventoAcademico (PUT /eventos-academicos/update).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class EventoAcademicoPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador do evento acadêmico é obrigatório para atualização.")
    private Long id;

    @JsonProperty("curso_id")
    private Long cursoId;

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("turma_base_id")
    private Long turmaBaseId;

    @JsonProperty("camada")
    @NotNull(message = "A camada do evento acadêmico é obrigatória (GERAL_CAMPUS, GERAL_CURSO ou DISCIPLINA).")
    private CamadaEventoEnum camada;

    @JsonProperty("tipo_evento")
    @NotNull(message = "O tipo do evento acadêmico é obrigatório.")
    private TipoEventoAcademicoEnum tipoEvento;

    @JsonProperty("status")
    @NotNull(message = "O status do evento acadêmico é obrigatório.")
    private StatusEventoAcademicoEnum status;

    @JsonProperty("titulo")
    @NotBlank(message = "O título do evento acadêmico é obrigatório.")
    @Size(max = 180, message = "O título do evento acadêmico deve ter no máximo 180 caracteres.")
    private String titulo;

    @JsonProperty("descricao")
    private String descricao;

    @JsonProperty("data_evento")
    @NotNull(message = "A data do evento acadêmico é obrigatória.")
    private LocalDate dataEvento;

    @JsonProperty("faixa_horario_id")
    private Long faixaHorarioId;

    @JsonProperty("peso_nota")
    @DecimalMin(value = "0.00", message = "O peso da nota não pode ser negativo.")
    @DecimalMax(value = "100.00", message = "O peso da nota não pode ultrapassar 100.00.")
    private BigDecimal pesoNota;

    @JsonProperty("local_evento")
    @Size(max = 120, message = "O local do evento deve ter no máximo 120 caracteres.")
    private String localEvento;

    @JsonProperty("impacta_outros_horarios")
    private Boolean impactaOutrosHorarios = Boolean.FALSE;

    @JsonProperty("minutos_extensao_prova")
    @Min(value = 0, message = "Os minutos de extensão de prova não podem ser negativos.")
    private Integer minutosExtensaoProva = 0;

    @JsonProperty("possui_conflito_detectado")
    private Boolean possuiConflitoDetectado = Boolean.FALSE;
}

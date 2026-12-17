package br.com.ifba.docente.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * DTO de requisição para criação e edição de prova/avaliação pelo docente autenticado
 * ({@code POST /docente/provas} e {@code PUT /docente/provas/{id}}).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DocenteProvaRequestDto {

    @JsonProperty("ofertaDisciplinaId")
    @JsonAlias({"oferta_disciplina_id"})
    private Long ofertaDisciplinaId;

    @JsonProperty("titulo")
    @NotBlank(message = "O título da avaliação é obrigatório.")
    @Size(max = 180, message = "O título da avaliação deve ter no máximo 180 caracteres.")
    private String titulo;

    @JsonProperty("tipoEvento")
    @JsonAlias({"tipo_evento", "tipo"})
    private String tipoEvento;

    @JsonProperty("dataEvento")
    @JsonAlias({"data_evento", "data"})
    @NotNull(message = "A data da avaliação é obrigatória.")
    private LocalDate dataEvento;

    @JsonProperty("faixaHorarioId")
    @JsonAlias({"faixa_horario_id"})
    private Long faixaHorarioId;

    @JsonProperty("faixaHorarioCodigo")
    @JsonAlias({"faixa_horario_codigo"})
    private String faixaHorarioCodigo;

    @JsonProperty("horaInicio")
    @JsonAlias({"hora_inicio"})
    private LocalTime horaInicio;

    @JsonProperty("horaFim")
    @JsonAlias({"hora_fim"})
    private LocalTime horaFim;

    @JsonProperty("descricao")
    @Size(max = 4000, message = "A descrição deve ter no máximo 4000 caracteres.")
    private String descricao;

    @JsonProperty("localEvento")
    @JsonAlias({"local_evento", "local"})
    @Size(max = 120, message = "O local do evento deve ter no máximo 120 caracteres.")
    private String localEvento;

    @JsonProperty("pesoNota")
    @JsonAlias({"peso_nota"})
    private BigDecimal pesoNota;

    @JsonProperty("impactaOutrosHorarios")
    @JsonAlias({"impacta_outros_horarios"})
    private Boolean impactaOutrosHorarios = Boolean.FALSE;

    @JsonProperty("minutosExtensaoProva")
    @JsonAlias({"minutos_extensao_prova"})
    @Min(value = 0, message = "Os minutos de extensão devem ser maiores ou iguais a zero.")
    @Max(value = 180, message = "Os minutos de extensão devem ser no máximo 180.")
    private Integer minutosExtensaoProva = 0;
}

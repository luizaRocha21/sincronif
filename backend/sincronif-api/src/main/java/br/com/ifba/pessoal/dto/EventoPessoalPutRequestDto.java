package br.com.ifba.pessoal.dto;

import br.com.ifba.infrastructure.enums.CategoriaEventoPessoalEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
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
 * DTO de requisição para atualização de um evento pessoal na Camada 4
 * (inclusive blocos de estudo gerados pela IA e marcos de TCC editáveis).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class EventoPessoalPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador do evento pessoal é obrigatório para atualização.")
    private Long id;

    @JsonProperty("periodo_letivo_id")
    private Long periodoLetivoId;

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("categoria")
    private CategoriaEventoPessoalEnum categoria = CategoriaEventoPessoalEnum.GERAL;

    @JsonProperty("titulo")
    @NotBlank(message = "O título do evento pessoal é obrigatório.")
    @Size(max = 160, message = "O título do evento pessoal deve ter no máximo 160 caracteres.")
    private String titulo;

    @JsonProperty("descricao")
    @Size(max = 4000, message = "A descrição deve ter no máximo 4000 caracteres.")
    private String descricao;

    @JsonProperty("data_evento")
    @NotNull(message = "A data do evento pessoal é obrigatória.")
    private LocalDate dataEvento;

    @JsonProperty("hora_inicio")
    private LocalTime horaInicio;

    @JsonProperty("hora_fim")
    private LocalTime horaFim;

    @JsonProperty("carga_horaria_horas")
    @DecimalMin(value = "0.0", inclusive = true, message = "A carga horária em horas não pode ser negativa.")
    @DecimalMax(value = "999.99", message = "A carga horária em horas deve ser de no máximo 999.99.")
    private BigDecimal cargaHorariaHoras;

    @JsonProperty("lembrete_minutos_antes")
    @Min(value = 0, message = "O tempo de lembrete não pode ser negativo.")
    @Max(value = 10080, message = "O tempo de lembrete deve ser de no máximo 10080 minutos (7 dias).")
    private Integer lembreteMinutosAntes = 30;

    @JsonProperty("concluido")
    private Boolean concluido = Boolean.FALSE;
}

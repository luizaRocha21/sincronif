package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * DTO de um bloco de estudo editável na Camada 4 gerado pela IA no plano semanal.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class BlocoEstudoSemanalDto {

    @JsonProperty("evento_pessoal_id")
    private Long eventoPessoalId;

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("disciplina_nome")
    private String disciplinaNome;

    @JsonProperty("titulo")
    private String titulo;

    @JsonProperty("descricao")
    private String descricao;

    @JsonProperty("data_evento")
    private LocalDate dataEvento;

    @JsonProperty("hora_inicio")
    private LocalTime horaInicio;

    @JsonProperty("hora_fim")
    private LocalTime horaFim;

    @JsonProperty("carga_horaria_horas")
    private BigDecimal cargaHorariaHoras;

    @JsonProperty("prioridade")
    private String prioridade;

    @JsonProperty("motivo_agendamento")
    private String motivoAgendamento;

    @JsonProperty("lembrete_minutos_antes")
    private Integer lembreteMinutosAntes;

    @JsonProperty("gerado_por_ia")
    private Boolean geradoPorIa;

    @JsonProperty("editavel")
    private Boolean editavel;

    @JsonProperty("concluido")
    private Boolean concluido;
}

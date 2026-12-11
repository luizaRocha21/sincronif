package br.com.ifba.pessoal.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

/**
 * DTO de resposta para representação de um item da agenda pessoal (Camada 4),
 * contemplando tanto compromissos pessoais quanto atividades sincronizadas do
 * Google Classroom com data de entrega (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class EventoPessoalGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("usuario_id")
    private Long usuarioId;

    @JsonProperty("periodo_letivo_id")
    private Long periodoLetivoId;

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("categoria")
    private String categoria;

    @JsonProperty("origem")
    private String origem = "PESSOAL";

    @JsonProperty("origem_rotulo")
    private String origemRotulo = "Agenda Pessoal";

    @JsonProperty("materia_nome")
    private String materiaNome;

    @JsonProperty("status_entrega")
    private String statusEntrega;

    @JsonProperty("link_classroom")
    private String linkClassroom;

    @JsonProperty("codigo_marco_tcc")
    private String codigoMarcoTcc;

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

    @JsonProperty("lembrete_minutos_antes")
    private Integer lembreteMinutosAntes;

    @JsonProperty("gerado_por_ia")
    private Boolean geradoPorIa;

    @JsonProperty("editavel")
    private Boolean editavel;

    @JsonProperty("concluido")
    private Boolean concluido;

    @JsonProperty("criado_em")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizado_em")
    private OffsetDateTime atualizadoEm;
}

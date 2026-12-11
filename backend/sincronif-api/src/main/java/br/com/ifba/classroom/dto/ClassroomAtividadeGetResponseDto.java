package br.com.ifba.classroom.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * DTO de resposta para representação de uma atividade ou material sincronizado do
 * Google Classroom para o usuário autenticado (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ClassroomAtividadeGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("usuarioId")
    private Long usuarioId;

    @JsonProperty("turmaId")
    private Long turmaId;

    @JsonProperty("turmaNome")
    private String turmaNome;

    @JsonProperty("googleCourseId")
    private String googleCourseId;

    @JsonProperty("googleCourseworkId")
    private String googleCourseworkId;

    @JsonProperty("titulo")
    private String titulo;

    @JsonProperty("descricao")
    private String descricao;

    @JsonProperty("tipo")
    private String tipo;

    @JsonProperty("dataEntrega")
    private OffsetDateTime dataEntrega;

    @JsonProperty("pontuacaoMaxima")
    private BigDecimal pontuacaoMaxima;

    @JsonProperty("statusEntrega")
    private String statusEntrega;

    @JsonProperty("linkClassroom")
    private String linkClassroom;

    @JsonProperty("atualizadoEm")
    private OffsetDateTime atualizadoEm;
}

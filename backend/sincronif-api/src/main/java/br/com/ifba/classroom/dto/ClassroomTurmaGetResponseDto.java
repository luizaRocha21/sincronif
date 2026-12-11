package br.com.ifba.classroom.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * DTO de resposta para representação de uma turma sincronizada do Google Classroom
 * acompanhada da contagem de atividades pendentes (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ClassroomTurmaGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("usuarioId")
    private Long usuarioId;

    @JsonProperty("googleCourseId")
    private String googleCourseId;

    @JsonProperty("nome")
    private String nome;

    @JsonProperty("secao")
    private String secao;

    @JsonProperty("sala")
    private String sala;

    @JsonProperty("descricao")
    private String descricao;

    @JsonProperty("linkClassroom")
    private String linkClassroom;

    @JsonProperty("estado")
    private String estado;

    @JsonProperty("sincronizadoEm")
    private OffsetDateTime sincronizadoEm;

    @JsonProperty("atividadesPendentes")
    private Long atividadesPendentes = 0L;
}

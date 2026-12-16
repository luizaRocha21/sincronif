package br.com.ifba.oferta.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de OfertaDisciplina.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class OfertaDisciplinaGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("curso_id")
    private Long cursoId;

    @JsonProperty("periodo_letivo_id")
    private Long periodoLetivoId;

    @JsonProperty("disciplina_id")
    private Long disciplinaId;

    @JsonProperty("turma_base_id")
    private Long turmaBaseId;

    @JsonProperty("docente_responsavel_id")
    private Long docenteResponsavelId;

    @JsonProperty("docente_apoio_id")
    private Long docenteApoioId;

    @JsonProperty("diario_suap")
    private String diarioSuap;

    @JsonProperty("codigo_oferta")
    private String codigoOferta;

    @JsonProperty("sala_padrao")
    private String salaPadrao;

    @JsonProperty("classroom_course_id")
    private String classroomCourseId;

    @JsonProperty("classroom_link")
    private String classroomLink;

    @JsonProperty("vagas_totais")
    private Integer vagasTotais;

    @JsonProperty("ativa")
    private Boolean ativa;

    @JsonProperty("codigoDisciplina")
    private String codigoDisciplina;

    @JsonProperty("siglaDisciplina")
    private String siglaDisciplina;

    @JsonProperty("nomeDisciplina")
    private String nomeDisciplina;

    @JsonProperty("criado_em")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizado_em")
    private OffsetDateTime atualizadoEm;

    @JsonProperty("ofertaDisciplinaId")
    public Long getOfertaDisciplinaId() {
        return this.id;
    }

    @JsonProperty("disciplinaNome")
    public String getDisciplinaNome() {
        return this.nomeDisciplina;
    }

    @JsonProperty("diarioSuap")
    public String getDiarioSuapCamel() {
        return this.diarioSuap;
    }
}

package br.com.ifba.sessaoaula.dto;

import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de SessaoAula.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SessaoAulaGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("curso_id")
    private Long cursoId;

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("horario_oferta_id")
    private Long horarioOfertaId;

    @JsonProperty("faixa_horario_id")
    private Long faixaHorarioId;

    @JsonProperty("docente_efetivo_id")
    private Long docenteEfetivoId;

    @JsonProperty("data_aula")
    private LocalDate dataAula;

    @JsonProperty("status")
    private StatusSessaoAulaEnum status;

    @JsonProperty("conteudo_programatico")
    private String conteudoProgramatico;

    @JsonProperty("observacao_estudantes")
    private String observacaoEstudantes;

    @JsonProperty("sala_utilizada")
    private String salaUtilizada;

    @JsonProperty("motivo_alteracao")
    private String motivoAlteracao;

    @JsonProperty("comentario_docente")
    private String comentarioDocente;

    @JsonProperty("confirmada_pelo_docente")
    private Boolean confirmadaPeloDocente;

    @JsonProperty("criado_em")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizado_em")
    private OffsetDateTime atualizadoEm;
}

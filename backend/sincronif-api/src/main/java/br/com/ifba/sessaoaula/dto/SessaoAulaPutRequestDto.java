package br.com.ifba.sessaoaula.dto;

import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição para atualização de SessaoAula (PUT /sessoes-aula/update).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SessaoAulaPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador da sessão de aula é obrigatório para atualização.")
    private Long id;

    @JsonProperty("curso_id")
    @NotNull(message = "O identificador do curso é obrigatório.")
    private Long cursoId;

    @JsonProperty("oferta_disciplina_id")
    @NotNull(message = "O identificador da oferta de disciplina é obrigatório.")
    private Long ofertaDisciplinaId;

    @JsonProperty("horario_oferta_id")
    private Long horarioOfertaId;

    @JsonProperty("faixa_horario_id")
    @NotNull(message = "O identificador da faixa de horário é obrigatório.")
    private Long faixaHorarioId;

    @JsonProperty("docente_efetivo_id")
    @NotNull(message = "O identificador do docente efetivo é obrigatório.")
    private Long docenteEfetivoId;

    @JsonProperty("data_aula")
    @NotNull(message = "A data da aula é obrigatória.")
    private LocalDate dataAula;

    @JsonProperty("status")
    @NotNull(message = "O status da sessão de aula é obrigatório.")
    private StatusSessaoAulaEnum status;

    @JsonProperty("conteudo_programatico")
    @Size(max = 255, message = "O conteúdo programático deve ter no máximo 255 caracteres.")
    private String conteudoProgramatico;

    @JsonProperty("observacao_estudantes")
    private String observacaoEstudantes;

    @JsonProperty("sala_utilizada")
    @Size(max = 80, message = "A sala utilizada deve ter no máximo 80 caracteres.")
    private String salaUtilizada;

    @JsonProperty("motivo_alteracao")
    private String motivoAlteracao;

    @JsonProperty("comentario_docente")
    private String comentarioDocente;

    @JsonProperty("confirmada_pelo_docente")
    private Boolean confirmadaPeloDocente;
}

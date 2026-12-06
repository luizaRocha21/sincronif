package br.com.ifba.reposicao.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição POST para abertura de {@code AcordoLiberacao} em opções
 * nível {@code AMARELO} (sem id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AcordoLiberacaoPostRequestDto {

    @JsonProperty("curso_id")
    @NotNull(message = "O identificador do curso é obrigatório.")
    private Long cursoId;

    @JsonProperty("solicitacao_reposicao_id")
    private Long solicitacaoReposicaoId;

    @JsonProperty("sessao_aula_id")
    @NotNull(message = "O identificador da sessão de aula de referência é obrigatório.")
    private Long sessaoAulaId;

    @JsonProperty("docente_cedente_id")
    @NotNull(message = "O identificador do docente cedente é obrigatório.")
    private Long docenteCedenteId;

    @JsonProperty("docente_receptor_id")
    private Long docenteReceptorId;

    @JsonProperty("representante_turma_id")
    private Long representanteTurmaId;

    @JsonProperty("data_acordo")
    @NotNull(message = "A data do acordo de liberação é obrigatória.")
    private LocalDate dataAcordo;

    @JsonProperty("faixa_horario_reposicao_id")
    private Long faixaHorarioReposicaoId;

    @JsonProperty("tipo_acordo")
    @Size(max = 60, message = "O tipo de acordo deve ter no máximo 60 caracteres.")
    private String tipoAcordo = "LIBERACAO_HORARIO";

    @JsonProperty("atividade_compensatoria")
    @Size(max = 2000, message = "A atividade compensatória deve ter no máximo 2000 caracteres.")
    private String atividadeCompensatoria;
}

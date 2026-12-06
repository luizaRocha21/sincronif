package br.com.ifba.reposicao.dto;

import br.com.ifba.infrastructure.enums.StatusFluxoAprovacaoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição PUT para atualização de {@code AcordoLiberacao} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AcordoLiberacaoPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador do acordo de liberação é obrigatório.")
    private Long id;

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
    @NotBlank(message = "O tipo de acordo é obrigatório.")
    @Size(max = 60, message = "O tipo de acordo deve ter no máximo 60 caracteres.")
    private String tipoAcordo;

    @JsonProperty("atividade_compensatoria")
    @Size(max = 2000, message = "A atividade compensatória deve ter no máximo 2000 caracteres.")
    private String atividadeCompensatoria;

    @JsonProperty("status")
    @NotNull(message = "O status do acordo de liberação é obrigatório.")
    private StatusFluxoAprovacaoEnum status;
}

package br.com.ifba.reposicao.dto;

import br.com.ifba.infrastructure.enums.ClassificacaoSlotEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição POST para abertura de solicitação de reposição de aula
 * em opções nível {@code AMARELO} (sem id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SolicitacaoReposicaoPostRequestDto {

    @JsonProperty("curso_id")
    @NotNull(message = "O identificador do curso é obrigatório.")
    private Long cursoId;

    @JsonProperty("oferta_disciplina_id")
    @NotNull(message = "O identificador da oferta de disciplina é obrigatório.")
    private Long ofertaDisciplinaId;

    @JsonProperty("sessao_aula_perdida_id")
    private Long sessaoAulaPerdidaId;

    @JsonProperty("docente_solicitante_id")
    @NotNull(message = "O identificador do docente solicitante é obrigatório.")
    private Long docenteSolicitanteId;

    @JsonProperty("representante_validador_id")
    private Long representanteValidadorId;

    @JsonProperty("data_sugerida")
    @NotNull(message = "A data sugerida para a reposição é obrigatória.")
    private LocalDate dataSugerida;

    @JsonProperty("faixa_horario_sugerida_id")
    @NotNull(message = "A faixa de horário sugerida é obrigatória.")
    private Long faixaHorarioSugeridaId;

    @JsonProperty("classificacao_slot")
    private ClassificacaoSlotEnum classificacaoSlot = ClassificacaoSlotEnum.AMARELO;

    @JsonProperty("score_slot")
    @Min(value = 0, message = "O score do slot deve ser no mínimo 0.")
    @Max(value = 100, message = "O score do slot deve ser no máximo 100.")
    private Integer scoreSlot;

    @JsonProperty("justificativa")
    @NotBlank(message = "A justificativa da solicitação de reposição é obrigatória.")
    @Size(max = 2000, message = "A justificativa deve ter no máximo 2000 caracteres.")
    private String justificativa;
}

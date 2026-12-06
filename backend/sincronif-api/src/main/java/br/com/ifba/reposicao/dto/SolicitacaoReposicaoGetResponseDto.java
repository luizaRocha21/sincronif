package br.com.ifba.reposicao.dto;

import br.com.ifba.infrastructure.enums.ClassificacaoSlotEnum;
import br.com.ifba.infrastructure.enums.StatusFluxoAprovacaoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * DTO de resposta GET para consultas de {@code SolicitacaoReposicao} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SolicitacaoReposicaoGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("curso_id")
    private Long cursoId;

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("sessao_aula_perdida_id")
    private Long sessaoAulaPerdidaId;

    @JsonProperty("sessao_gerada_id")
    private Long sessaoGeradaId;

    @JsonProperty("docente_solicitante_id")
    private Long docenteSolicitanteId;

    @JsonProperty("representante_validador_id")
    private Long representanteValidadorId;

    @JsonProperty("coordenador_aprovador_id")
    private Long coordenadorAprovadorId;

    @JsonProperty("data_sugerida")
    private LocalDate dataSugerida;

    @JsonProperty("faixa_horario_sugerida_id")
    private Long faixaHorarioSugeridaId;

    @JsonProperty("classificacao_slot")
    private ClassificacaoSlotEnum classificacaoSlot;

    @JsonProperty("score_slot")
    private Integer scoreSlot;

    @JsonProperty("justificativa")
    private String justificativa;

    @JsonProperty("status")
    private StatusFluxoAprovacaoEnum status;

    @JsonProperty("votos_favoraveis_turma")
    private Integer votosFavoraveisTurma;

    @JsonProperty("votos_contrarios_turma")
    private Integer votosContrariosTurma;

    @JsonProperty("parecer_final")
    private String parecerFinal;

    @JsonProperty("criado_em")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizado_em")
    private OffsetDateTime atualizadoEm;
}

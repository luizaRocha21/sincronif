package br.com.ifba.reposicao.dto;

import br.com.ifba.infrastructure.enums.StatusFluxoAprovacaoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * DTO de resposta GET para consultas de {@code AcordoLiberacao} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AcordoLiberacaoGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("curso_id")
    private Long cursoId;

    @JsonProperty("solicitacao_reposicao_id")
    private Long solicitacaoReposicaoId;

    @JsonProperty("sessao_aula_id")
    private Long sessaoAulaId;

    @JsonProperty("sessao_gerada_id")
    private Long sessaoGeradaId;

    @JsonProperty("docente_cedente_id")
    private Long docenteCedenteId;

    @JsonProperty("docente_receptor_id")
    private Long docenteReceptorId;

    @JsonProperty("representante_turma_id")
    private Long representanteTurmaId;

    @JsonProperty("data_acordo")
    private LocalDate dataAcordo;

    @JsonProperty("faixa_horario_reposicao_id")
    private Long faixaHorarioReposicaoId;

    @JsonProperty("tipo_acordo")
    private String tipoAcordo;

    @JsonProperty("atividade_compensatoria")
    private String atividadeCompensatoria;

    @JsonProperty("status")
    private StatusFluxoAprovacaoEnum status;

    @JsonProperty("assinado_docente_em")
    private OffsetDateTime assinadoDocenteEm;

    @JsonProperty("assinado_representante_em")
    private OffsetDateTime assinadoRepresentanteEm;

    @JsonProperty("criado_em")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizado_em")
    private OffsetDateTime atualizadoEm;
}

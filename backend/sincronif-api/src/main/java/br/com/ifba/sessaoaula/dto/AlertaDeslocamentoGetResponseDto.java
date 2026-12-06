package br.com.ifba.sessaoaula.dto;

import br.com.ifba.infrastructure.enums.NivelAlertaDeslocamentoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

/**
 * DTO de resposta 1:1 de AlertaDeslocamento em conformidade com a LGPD:
 * expõe exclusivamente contagens agregadas e o menor horário de saída, sem qualquer PII estudantil.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AlertaDeslocamentoGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("sessao_aula_id")
    private Long sessaoAulaId;

    @JsonProperty("curso_id")
    private Long cursoId;

    @JsonProperty("data_referencia")
    private LocalDate dataReferencia;

    @JsonProperty("nivel_alerta")
    private NivelAlertaDeslocamentoEnum nivelAlerta;

    @JsonProperty("qtd_alunos_total")
    private Integer qtdAlunosTotal;

    @JsonProperty("qtd_alunos_deslocamento")
    private Integer qtdAlunosDeslocamento;

    @JsonProperty("qtd_alunos_aula_unica")
    private Integer qtdAlunosAulaUnica;

    @JsonProperty("menor_horario_saida")
    private LocalTime menorHorarioSaida;

    @JsonProperty("menor_saida_aula_unica")
    private LocalTime menorSaidaAulaUnica;

    @JsonProperty("notificacao_disparada")
    private Boolean notificacaoDisparada;

    @JsonProperty("disparado_em")
    private OffsetDateTime disparadoEm;

    @JsonProperty("criado_em")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizado_em")
    private OffsetDateTime atualizadoEm;
}

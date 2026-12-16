package br.com.ifba.sessaoaula.dto;

import br.com.ifba.infrastructure.enums.NivelAlertaDeslocamentoEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de SessaoAula, enriquecido com métricas de deslocamento
 * calculadas em tempo real.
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

    @JsonProperty("nivel_alerta")
    private NivelAlertaDeslocamentoEnum nivelAlerta;

    @JsonProperty("eh_minha_disciplina")
    private Boolean ehMinhaDisciplina;

    @JsonProperty("criado_em")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizado_em")
    private OffsetDateTime atualizadoEm;

    @JsonProperty("qtdAlunosTotal")
    public Integer getQtdAlunosTotalCamel() {
        return this.qtdAlunosTotal;
    }

    @JsonProperty("qtdAlunosDeslocamento")
    public Integer getQtdAlunosDeslocamentoCamel() {
        return this.qtdAlunosDeslocamento;
    }

    @JsonProperty("qtdAlunosAulaUnica")
    public Integer getQtdAlunosAulaUnicaCamel() {
        return this.qtdAlunosAulaUnica;
    }

    @JsonProperty("menorHorarioSaida")
    public LocalTime getMenorHorarioSaidaCamel() {
        return this.menorHorarioSaida;
    }

    @JsonProperty("menorSaidaAulaUnica")
    public LocalTime getMenorSaidaAulaUnicaCamel() {
        return this.menorSaidaAulaUnica;
    }

    @JsonProperty("ehMinhaDisciplina")
    public Boolean getEhMinhaDisciplinaCamel() {
        return this.ehMinhaDisciplina;
    }
}

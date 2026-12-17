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

    @JsonProperty("faixa_horario_codigo")
    private String faixaHorarioCodigo;

    @JsonProperty("faixa_horario")
    private String faixaHorario;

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

    @JsonProperty("docente_nome")
    private String docenteNome;

    @JsonProperty("disciplina_codigo")
    private String disciplinaCodigo;

    @JsonProperty("disciplina_nome")
    private String disciplinaNome;

    @JsonProperty("turma_nome")
    private String turmaNome;

    @JsonProperty("abrangencia_impacto")
    private String abrangenciaImpacto;

    @JsonProperty("qtd_alunos_impactados")
    private Integer qtdAlunosImpactados;

    @JsonProperty("todos_alunos_impactados")
    private Boolean todosAlunosImpactados;

    @JsonProperty("aula_impactada")
    private Boolean aulaImpactada;

    @JsonProperty("motivo_impacto")
    private String motivoImpacto;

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

    @JsonProperty("docenteNome")
    public String getDocenteNomeCamel() {
        return this.docenteNome;
    }

    @JsonProperty("disciplinaCodigo")
    public String getDisciplinaCodigoCamel() {
        return this.disciplinaCodigo;
    }

    @JsonProperty("disciplinaNome")
    public String getDisciplinaNomeCamel() {
        return this.disciplinaNome;
    }

    @JsonProperty("turmaNome")
    public String getTurmaNomeCamel() {
        return this.turmaNome;
    }

    @JsonProperty("abrangenciaImpacto")
    public String getAbrangenciaImpactoCamel() {
        return this.abrangenciaImpacto;
    }

    @JsonProperty("qtdAlunosImpactados")
    public Integer getQtdAlunosImpactadosCamel() {
        return this.qtdAlunosImpactados;
    }

    @JsonProperty("todosAlunosImpactados")
    public Boolean getTodosAlunosImpactadosCamel() {
        return this.todosAlunosImpactados;
    }

    @JsonProperty("aulaImpactada")
    public Boolean getAulaImpactadaCamel() {
        return this.aulaImpactada;
    }

    @JsonProperty("motivoImpacto")
    public String getMotivoImpactoCamel() {
        return this.motivoImpacto;
    }

    @JsonProperty("faixaHorarioCodigo")
    public String getFaixaHorarioCodigoCamel() {
        return this.faixaHorarioCodigo;
    }

    @JsonProperty("faixaHorario")
    public String getFaixaHorarioCamel() {
        return this.faixaHorario;
    }

    @JsonProperty("dataAula")
    public LocalDate getDataAulaCamel() {
        return this.dataAula;
    }

    @JsonProperty("comentarioDocente")
    public String getComentarioDocenteCamel() {
        return this.comentarioDocente;
    }
}

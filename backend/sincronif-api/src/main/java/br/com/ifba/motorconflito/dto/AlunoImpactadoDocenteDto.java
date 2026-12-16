package br.com.ifba.motorconflito.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO minimizado conforme LGPD (RF14) representando um estudante de um docente específico
 * impactado por um evento acadêmico. Omite cidade, transporte, NAPNE e janelas privadas.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AlunoImpactadoDocenteDto {

    @JsonProperty("perfil_estudante_id")
    private Long perfilEstudanteId;

    @JsonProperty("usuario_id")
    private Long usuarioId;

    @JsonProperty("nome_completo")
    private String nomeCompleto;

    @JsonProperty("nome_exibicao")
    private String nomeExibicao;

    @JsonProperty("matricula_suap")
    private String matriculaSuap;

    @JsonProperty("curso_id")
    private Long cursoId;

    @JsonProperty("turma_base_id")
    private Long turmaBaseId;

    @JsonProperty("oferta_disciplina_docente_id")
    private Long ofertaDisciplinaDocenteId;

    @JsonProperty("sessao_aula_docente_id")
    private Long sessaoAulaDocenteId;

    @JsonProperty("faixa_horario_codigo")
    private String faixaHorarioCodigo;

    @JsonProperty("mesmo_horario_evento")
    private Boolean mesmoHorarioEvento;

    @JsonProperty("disciplina_codigo")
    private String disciplinaCodigo;

    @JsonProperty("disciplina_nome")
    private String disciplinaNome;

    @JsonProperty("turma_nome")
    private String turmaNome;

    @JsonProperty("curso_sigla")
    private String cursoSigla;

    public AlunoImpactadoDocenteDto(
            Long perfilEstudanteId,
            Long usuarioId,
            String nomeCompleto,
            String nomeExibicao,
            String matriculaSuap,
            Long cursoId,
            Long turmaBaseId,
            Long ofertaDisciplinaDocenteId,
            Long sessaoAulaDocenteId,
            String faixaHorarioCodigo,
            Boolean mesmoHorarioEvento) {
        this(
                perfilEstudanteId,
                usuarioId,
                nomeCompleto,
                nomeExibicao,
                matriculaSuap,
                cursoId,
                turmaBaseId,
                ofertaDisciplinaDocenteId,
                sessaoAulaDocenteId,
                faixaHorarioCodigo,
                mesmoHorarioEvento,
                null,
                null,
                null,
                null
        );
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

    @JsonProperty("cursoSigla")
    public String getCursoSiglaCamel() {
        return this.cursoSigla;
    }
}

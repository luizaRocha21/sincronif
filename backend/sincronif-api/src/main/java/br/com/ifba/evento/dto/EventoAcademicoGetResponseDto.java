package br.com.ifba.evento.dto;

import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de EventoAcademico.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class EventoAcademicoGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("curso_id")
    private Long cursoId;

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("turma_base_id")
    private Long turmaBaseId;

    @JsonProperty("criado_por_usuario_id")
    private Long criadoPorUsuarioId;

    @JsonProperty("camada")
    private CamadaEventoEnum camada;

    @JsonProperty("tipo_evento")
    private TipoEventoAcademicoEnum tipoEvento;

    @JsonProperty("status")
    private StatusEventoAcademicoEnum status;

    @JsonProperty("titulo")
    private String titulo;

    @JsonProperty("descricao")
    private String descricao;

    @JsonProperty("data_evento")
    private LocalDate dataEvento;

    @JsonProperty("faixa_horario_id")
    private Long faixaHorarioId;

    @JsonProperty("peso_nota")
    private BigDecimal pesoNota;

    @JsonProperty("local_evento")
    private String localEvento;

    @JsonProperty("impacta_outros_horarios")
    private Boolean impactaOutrosHorarios;

    @JsonProperty("minutos_extensao_prova")
    private Integer minutosExtensaoProva;

    @JsonProperty("possui_conflito_detectado")
    private Boolean possuiConflitoDetectado;

    @JsonProperty("propagado_camada_2b")
    private Boolean propagadoCamada2b;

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

    @JsonProperty("criado_em")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizado_em")
    private OffsetDateTime atualizadoEm;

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
}

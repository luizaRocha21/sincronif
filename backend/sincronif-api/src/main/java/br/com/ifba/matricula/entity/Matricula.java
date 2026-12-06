package br.com.ifba.matricula.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.infrastructure.enums.OrigemMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Entidade associativa N:N que representa a matrícula de um estudante em uma oferta de disciplina,
 * com rastreamento de origem (OrigemMatriculaEnum) e situação acadêmica (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(
        name = "matriculas",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_matricula_oferta_estudante",
                columnNames = {"oferta_disciplina_id", "perfil_estudante_id"}
        )
)
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class Matricula extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @Column(name = "perfil_estudante_id", nullable = false)
    private Long perfilEstudanteId;

    @Enumerated(EnumType.STRING)
    @Column(name = "origem_matricula", nullable = false, length = 30)
    private OrigemMatriculaEnum origemMatricula = OrigemMatriculaEnum.MANUAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private StatusMatriculaEnum status = StatusMatriculaEnum.CURSANDO;

    @Column(name = "diario_suap_local", length = 60)
    private String diarioSuapLocal;

    @Column(name = "disciplina_nome_local", length = 160)
    private String disciplinaNomeLocal;

    @Column(name = "horarios_locais_json", columnDefinition = "TEXT")
    private String horariosLocaisJson;

    @Column(name = "mesclavel", nullable = false)
    private Boolean mesclavel = Boolean.FALSE;

    @Column(name = "media_parcial", precision = 4, scale = 2)
    private BigDecimal mediaParcial;

    @Column(name = "total_faltas", nullable = false)
    private Integer totalFaltas = 0;

    @Column(name = "percentual_frequencia", nullable = false, precision = 5, scale = 2)
    private BigDecimal percentualFrequencia = new BigDecimal("100.00");

    @Column(name = "notificacao_push_ativa", nullable = false)
    private Boolean notificacaoPushAtiva = Boolean.TRUE;

    @Column(name = "data_matricula", nullable = false, updatable = false)
    private OffsetDateTime dataMatricula;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.dataMatricula = agora;
        this.atualizadoEm = agora;
        if (this.origemMatricula == null) {
            this.origemMatricula = OrigemMatriculaEnum.MANUAL;
        }
        if (this.status == null) {
            this.status = StatusMatriculaEnum.CURSANDO;
        }
        if (this.mesclavel == null) {
            this.mesclavel = this.origemMatricula == OrigemMatriculaEnum.PRINT_SUAP_LOCAL
                    && this.ofertaDisciplinaId == null;
        }
        if (this.totalFaltas == null) {
            this.totalFaltas = 0;
        }
        if (this.percentualFrequencia == null) {
            this.percentualFrequencia = new BigDecimal("100.00");
        }
        if (this.notificacaoPushAtiva == null) {
            this.notificacaoPushAtiva = Boolean.TRUE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }
}

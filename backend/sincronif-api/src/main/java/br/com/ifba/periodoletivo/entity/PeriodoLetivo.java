package br.com.ifba.periodoletivo.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Entidade que representa um período letivo institucional vinculado a uma modalidade de ensino (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(
        name = "periodos_letivos",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_periodo_modalidade_codigo",
                columnNames = {"modalidade_id", "codigo"}
        )
)
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class PeriodoLetivo extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "modalidade_id", nullable = false)
    private Long modalidadeId;

    @Column(name = "codigo", nullable = false, length = 25)
    private String codigo;

    @Column(name = "ano", nullable = false)
    private Integer ano;

    @Column(name = "semestre")
    private Integer semestre;

    @Column(name = "data_inicio", nullable = false)
    private LocalDate dataInicio;

    @Column(name = "data_fim", nullable = false)
    private LocalDate dataFim;

    @Column(name = "em_andamento", nullable = false)
    private Boolean emAndamento = Boolean.FALSE;

    @Column(name = "ativo", nullable = false)
    private Boolean ativo = Boolean.TRUE;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        if (this.emAndamento == null) {
            this.emAndamento = Boolean.FALSE;
        }
        if (this.ativo == null) {
            this.ativo = Boolean.TRUE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }
}

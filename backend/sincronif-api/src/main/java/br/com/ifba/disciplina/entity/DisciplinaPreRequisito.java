package br.com.ifba.disciplina.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * Entidade associativa N:N entre disciplinas e seus pré-requisitos/co-requisitos (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(
        name = "disciplinas_prerequisitos",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_disciplina_prerequisito",
                columnNames = {"disciplina_id", "prerequisito_id"}
        )
)
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class DisciplinaPreRequisito extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "curso_id", nullable = false)
    private Long cursoId;

    @Column(name = "disciplina_id", nullable = false)
    private Long disciplinaId;

    @Column(name = "prerequisito_id", nullable = false)
    private Long prerequisitoId;

    @Column(name = "eh_corequisito", nullable = false)
    private Boolean ehCorequisito = Boolean.FALSE;

    @Column(name = "obrigatorio", nullable = false)
    private Boolean obrigatorio = Boolean.TRUE;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @PrePersist
    protected void onCreate() {
        this.criadoEm = OffsetDateTime.now();
        if (this.ehCorequisito == null) {
            this.ehCorequisito = Boolean.FALSE;
        }
        if (this.obrigatorio == null) {
            this.obrigatorio = Boolean.TRUE;
        }
    }
}

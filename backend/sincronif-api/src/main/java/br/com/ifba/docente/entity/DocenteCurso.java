package br.com.ifba.docente.entity;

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
 * Entidade associativa N:N entre PerfilDocente e Curso, permitindo atuação simultânea
 * de um mesmo docente em múltiplos cursos (ex.: ADS e MIND - padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(
        name = "docentes_cursos",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_docente_curso",
                columnNames = {"perfil_docente_id", "curso_id"}
        )
)
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class DocenteCurso extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "perfil_docente_id", nullable = false)
    private Long perfilDocenteId;

    @Column(name = "curso_id", nullable = false)
    private Long cursoId;

    @Column(name = "atuacao_principal", nullable = false)
    private Boolean atuacaoPrincipal = Boolean.FALSE;

    @Column(name = "ativo", nullable = false)
    private Boolean ativo = Boolean.TRUE;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @PrePersist
    protected void onCreate() {
        this.criadoEm = OffsetDateTime.now();
        if (this.atuacaoPrincipal == null) {
            this.atuacaoPrincipal = Boolean.FALSE;
        }
        if (this.ativo == null) {
            this.ativo = Boolean.TRUE;
        }
    }
}

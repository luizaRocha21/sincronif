package br.com.ifba.classroom.entity;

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

import java.time.OffsetDateTime;

/**
 * Entidade que representa uma turma/matéria do Google Classroom sincronizada para um usuário
 * autenticado no SincronIF, com unicidade por {@code (usuario_id, google_course_id)} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(
        name = "classroom_turmas",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_classroom_turmas_usuario_course",
                columnNames = {"usuario_id", "google_course_id"}
        )
)
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ClassroomTurma extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "google_course_id", nullable = false, length = 120)
    private String googleCourseId;

    @Column(name = "nome", nullable = false, length = 255)
    private String nome;

    @Column(name = "secao", length = 255)
    private String secao;

    @Column(name = "sala", length = 160)
    private String sala;

    @Column(name = "descricao", columnDefinition = "TEXT")
    private String descricao;

    @Column(name = "link_classroom", columnDefinition = "TEXT")
    private String linkClassroom;

    @Column(name = "estado", nullable = false, length = 40)
    private String estado = "ACTIVE";

    @Column(name = "sincronizado_em", nullable = false)
    private OffsetDateTime sincronizadoEm;

    @PrePersist
    protected void onCreate() {
        if (this.estado == null || this.estado.isBlank()) {
            this.estado = "ACTIVE";
        }
        if (this.sincronizadoEm == null) {
            this.sincronizadoEm = OffsetDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        if (this.estado == null || this.estado.isBlank()) {
            this.estado = "ACTIVE";
        }
        if (this.sincronizadoEm == null) {
            this.sincronizadoEm = OffsetDateTime.now();
        }
    }
}

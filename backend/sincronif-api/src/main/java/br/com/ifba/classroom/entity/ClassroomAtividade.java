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

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Entidade que representa uma atividade ou material sincronizado do Google Classroom para um
 * usuário autenticado no SincronIF, vinculada à respectiva {@link ClassroomTurma} e com unicidade
 * por {@code (usuario_id, google_course_id, google_coursework_id)} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(
        name = "classroom_atividades",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_classroom_atividades_usuario_coursework",
                columnNames = {"usuario_id", "google_course_id", "google_coursework_id"}
        )
)
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ClassroomAtividade extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "turma_id", nullable = false)
    private Long turmaId;

    @Column(name = "google_course_id", nullable = false, length = 120)
    private String googleCourseId;

    @Column(name = "google_coursework_id", nullable = false, length = 140)
    private String googleCourseworkId;

    @Column(name = "titulo", nullable = false, length = 255)
    private String titulo;

    @Column(name = "descricao", columnDefinition = "TEXT")
    private String descricao;

    @Column(name = "tipo", nullable = false, length = 60)
    private String tipo = "ASSIGNMENT";

    @Column(name = "data_entrega")
    private OffsetDateTime dataEntrega;

    @Column(name = "pontuacao_maxima", precision = 10, scale = 2)
    private BigDecimal pontuacaoMaxima;

    @Column(name = "status_entrega", nullable = false, length = 30)
    private String statusEntrega = "PENDENTE";

    @Column(name = "link_classroom", columnDefinition = "TEXT")
    private String linkClassroom;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        if (this.tipo == null || this.tipo.isBlank()) {
            this.tipo = "ASSIGNMENT";
        }
        if (this.statusEntrega == null || this.statusEntrega.isBlank()) {
            this.statusEntrega = "PENDENTE";
        }
        if (this.atualizadoEm == null) {
            this.atualizadoEm = OffsetDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        if (this.tipo == null || this.tipo.isBlank()) {
            this.tipo = "ASSIGNMENT";
        }
        if (this.statusEntrega == null || this.statusEntrega.isBlank()) {
            this.statusEntrega = "PENDENTE";
        }
        this.atualizadoEm = OffsetDateTime.now();
    }
}

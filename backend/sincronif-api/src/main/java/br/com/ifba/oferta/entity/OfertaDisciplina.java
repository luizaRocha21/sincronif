package br.com.ifba.oferta.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * Entidade que representa a oferta de uma disciplina em um período letivo, com diário SUAP
 * e vínculo opcional (nullable) a uma turma base (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "ofertas_disciplina")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class OfertaDisciplina extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "curso_id", nullable = false)
    private Long cursoId;

    @Column(name = "periodo_letivo_id", nullable = false)
    private Long periodoLetivoId;

    @Column(name = "disciplina_id", nullable = false)
    private Long disciplinaId;

    @Column(name = "turma_base_id")
    private Long turmaBaseId;

    @Column(name = "docente_responsavel_id", nullable = false)
    private Long docenteResponsavelId;

    @Column(name = "docente_apoio_id")
    private Long docenteApoioId;

    @Column(name = "diario_suap", nullable = false, unique = true, length = 50)
    private String diarioSuap;

    @Column(name = "codigo_oferta", nullable = false, unique = true, length = 50)
    private String codigoOferta;

    @Column(name = "sala_padrao", length = 80)
    private String salaPadrao;

    @Column(name = "classroom_course_id", length = 120)
    private String classroomCourseId;

    @Column(name = "classroom_link", columnDefinition = "TEXT")
    private String classroomLink;

    @Column(name = "vagas_totais", nullable = false)
    private Integer vagasTotais = 40;

    @Column(name = "ativa", nullable = false)
    private Boolean ativa = Boolean.TRUE;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        if (this.vagasTotais == null) {
            this.vagasTotais = 40;
        }
        if (this.ativa == null) {
            this.ativa = Boolean.TRUE;
        }
        if ((this.codigoOferta == null || this.codigoOferta.isBlank()) && this.diarioSuap != null) {
            this.codigoOferta = this.diarioSuap;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }
}

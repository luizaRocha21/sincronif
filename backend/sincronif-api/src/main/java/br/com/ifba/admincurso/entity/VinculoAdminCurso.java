package br.com.ifba.admincurso.entity;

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
 * Entidade que representa o vínculo de administrador/coordenador de um curso (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(
        name = "vinculos_admin_curso",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_vinculo_admin_usuario_curso",
                columnNames = {"usuario_id", "curso_id"}
        )
)
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class VinculoAdminCurso extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "curso_id", nullable = false)
    private Long cursoId;

    @Column(name = "cargo", nullable = false, length = 80)
    private String cargo = "COORDENADOR_CURSO";

    @Column(name = "portaria_designacao", length = 80)
    private String portariaDesignacao;

    @Column(name = "data_inicio", nullable = false)
    private LocalDate dataInicio = LocalDate.now();

    @Column(name = "data_fim")
    private LocalDate dataFim;

    @Column(name = "ativo", nullable = false)
    private Boolean ativo = Boolean.TRUE;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    /**
     * Verifica se o vínculo administrativo do curso está vigente na data atual.
     *
     * @return {@code true} se ativo e dentro do período [dataInicio, dataFim] (ou sem dataFim).
     */
    public boolean estaVigente() {
        LocalDate hoje = LocalDate.now();
        if (!Boolean.TRUE.equals(this.ativo) || this.dataInicio == null) {
            return false;
        }
        if (hoje.isBefore(this.dataInicio)) {
            return false;
        }
        return this.dataFim == null || !hoje.isAfter(this.dataFim);
    }

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        if (this.cargo == null || this.cargo.isBlank()) {
            this.cargo = "COORDENADOR_CURSO";
        }
        if (this.dataInicio == null) {
            this.dataInicio = LocalDate.now();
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

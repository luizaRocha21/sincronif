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
 * Entidade que representa um subperíodo letivo (unidade, bimestre ou etapa) dentro de um período letivo (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(
        name = "subperiodos_letivos",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_subperiodo_ordem",
                columnNames = {"periodo_letivo_id", "ordem"}
        )
)
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class SubperiodoLetivo extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "periodo_letivo_id", nullable = false)
    private Long periodoLetivoId;

    @Column(name = "nome", nullable = false, length = 80)
    private String nome;

    @Column(name = "ordem", nullable = false)
    private Integer ordem;

    @Column(name = "data_inicio", nullable = false)
    private LocalDate dataInicio;

    @Column(name = "data_fim", nullable = false)
    private LocalDate dataFim;

    @Column(name = "data_limite_fechamento_notas")
    private LocalDate dataLimiteFechamentoNotas;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }
}

package br.com.ifba.periodoletivo.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.infrastructure.enums.TipoDiaCalendarioEnum;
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

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Entidade que representa um dia registrado no calendário acadêmico base institucional (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(
        name = "dias_calendario_base",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_dia_calendario_periodo_data",
                columnNames = {"periodo_letivo_id", "data_referencia"}
        )
)
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class DiaCalendarioBase extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "periodo_letivo_id", nullable = false)
    private Long periodoLetivoId;

    @Column(name = "modalidade_id", nullable = false)
    private Long modalidadeId;

    @Column(name = "data_referencia", nullable = false)
    private LocalDate dataReferencia;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_dia", nullable = false, length = 40)
    private TipoDiaCalendarioEnum tipoDia = TipoDiaCalendarioEnum.LETIVO;

    @Column(name = "titulo", length = 160)
    private String titulo;

    @Column(name = "descricao", columnDefinition = "TEXT")
    private String descricao;

    @Column(name = "eh_dia_letivo", nullable = false)
    private Boolean ehDiaLetivo = Boolean.TRUE;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        if (this.tipoDia == null) {
            this.tipoDia = TipoDiaCalendarioEnum.LETIVO;
        }
        if (this.ehDiaLetivo == null) {
            this.ehDiaLetivo = Boolean.TRUE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }
}

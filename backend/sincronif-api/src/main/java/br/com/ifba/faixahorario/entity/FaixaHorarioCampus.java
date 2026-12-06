package br.com.ifba.faixahorario.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.infrastructure.enums.TurnoEnum;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalTime;
import java.time.OffsetDateTime;

/**
 * Entidade que representa uma faixa de horário institucional do campus (ex.: N12, N34, N56 - padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "faixas_horario_campus")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class FaixaHorarioCampus extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "codigo", nullable = false, unique = true, length = 15)
    private String codigo;

    @Enumerated(EnumType.STRING)
    @Column(name = "turno", nullable = false, length = 20)
    private TurnoEnum turno;

    @Column(name = "ordem", nullable = false)
    private Integer ordem;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    @Column(name = "hora_fim", nullable = false)
    private LocalTime horaFim;

    @Column(name = "quantidade_tempos", nullable = false)
    private Integer quantidadeTempos = 2;

    @Column(name = "descricao", length = 100)
    private String descricao;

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
        if (this.quantidadeTempos == null) {
            this.quantidadeTempos = 2;
        }
        if (this.ativa == null) {
            this.ativa = Boolean.TRUE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }
}

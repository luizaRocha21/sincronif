package br.com.ifba.oferta.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * Entidade que representa um horário semanal recorrente associado a uma oferta de disciplina (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(
        name = "horarios_oferta",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_oferta_dia_faixa",
                columnNames = {"oferta_disciplina_id", "dia_semana", "faixa_horario_id"}
        )
)
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class HorarioOferta extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "oferta_disciplina_id", nullable = false)
    private Long ofertaDisciplinaId;

    @Column(name = "faixa_horario_id", nullable = false)
    private Long faixaHorarioId;

    @Enumerated(EnumType.STRING)
    @Column(name = "dia_semana", nullable = false, length = 20)
    private DiaSemanaEnum diaSemana;

    @Column(name = "sala_especifica", length = 80)
    private String salaEspecifica;

    @Column(name = "ativo", nullable = false)
    private Boolean ativo = Boolean.TRUE;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @PrePersist
    protected void onCreate() {
        this.criadoEm = OffsetDateTime.now();
        if (this.ativo == null) {
            this.ativo = Boolean.TRUE;
        }
    }
}

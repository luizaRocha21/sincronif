package br.com.ifba.periodoletivo.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Entidade que representa um sábado letivo com referência a um dia útil substituído (1..5 - padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(
        name = "sabados_referencia",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_sabado_referencia_periodo_data",
                columnNames = {"periodo_letivo_id", "data_sabado"}
        )
)
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class SabadoReferencia extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "periodo_letivo_id", nullable = false)
    private Long periodoLetivoId;

    @Column(name = "modalidade_id", nullable = false)
    private Long modalidadeId;

    @Column(name = "dia_calendario_id")
    private Long diaCalendarioId;

    @Column(name = "data_sabado", nullable = false)
    private LocalDate dataSabado;

    @Enumerated(EnumType.STRING)
    @Column(name = "dia_semana_referencia", nullable = false, length = 20)
    private DiaSemanaEnum diaSemanaReferencia;

    /**
     * Representação numérica do dia útil substituído (1 = Segunda-feira .. 5 = Sexta-feira),
     * sincronizada com diaSemanaReferencia para compatibilidade com a coluna dia_semana_referencia no banco.
     */
    @Transient
    private Integer diaSemanaSubstituido;

    @Column(name = "observacao", length = 255)
    private String observacao;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        sincronizarDiaSemana();
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
        sincronizarDiaSemana();
    }

    @PostLoad
    protected void onLoad() {
        this.diaSemanaSubstituido = converterEnumParaNumero(this.diaSemanaReferencia);
    }

    public void sincronizarDiaSemana() {
        if (this.diaSemanaSubstituido != null) {
            this.diaSemanaReferencia = converterNumeroParaEnum(this.diaSemanaSubstituido);
        } else if (this.diaSemanaReferencia != null) {
            this.diaSemanaSubstituido = converterEnumParaNumero(this.diaSemanaReferencia);
        }
    }

    public static DiaSemanaEnum converterNumeroParaEnum(Integer diaSemanaSubstituido) {
        if (diaSemanaSubstituido == null) {
            return null;
        }
        return switch (diaSemanaSubstituido) {
            case 1 -> DiaSemanaEnum.SEGUNDA;
            case 2 -> DiaSemanaEnum.TERCA;
            case 3 -> DiaSemanaEnum.QUARTA;
            case 4 -> DiaSemanaEnum.QUINTA;
            case 5 -> DiaSemanaEnum.SEXTA;
            default -> null;
        };
    }

    public static Integer converterEnumParaNumero(DiaSemanaEnum diaSemana) {
        if (diaSemana == null) {
            return null;
        }
        return switch (diaSemana) {
            case SEGUNDA -> 1;
            case TERCA -> 2;
            case QUARTA -> 3;
            case QUINTA -> 4;
            case SEXTA -> 5;
            case SABADO -> null;
        };
    }
}

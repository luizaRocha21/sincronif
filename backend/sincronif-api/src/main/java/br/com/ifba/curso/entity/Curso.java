package br.com.ifba.curso.entity;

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

import java.time.OffsetDateTime;

/**
 * Entidade que representa um curso acadêmico vinculado a uma modalidade de ensino (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "cursos")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class Curso extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "modalidade_id", nullable = false)
    private Long modalidadeId;

    @Column(name = "codigo", nullable = false, unique = true, length = 30)
    private String codigo;

    @Column(name = "sigla", nullable = false, unique = true, length = 20)
    private String sigla;

    @Column(name = "nome", nullable = false, length = 160)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(name = "turno_padrao", nullable = false, length = 20)
    private TurnoEnum turnoPadrao = TurnoEnum.NOTURNO;

    @Column(name = "total_periodos", nullable = false)
    private Integer totalPeriodos = 6;

    @Column(name = "carga_horaria_total", nullable = false)
    private Integer cargaHorariaTotal = 2400;

    @Column(name = "carga_horaria_estagio", nullable = false)
    private Integer cargaHorariaEstagio = 0;

    @Column(name = "carga_horaria_atividades_complementares", nullable = false)
    private Integer cargaHorariaAtividadesComplementares = 0;

    @Column(name = "exige_tcc", nullable = false)
    private Boolean exigeTcc = Boolean.FALSE;

    @Column(name = "cor_tema_hex", nullable = false, length = 7)
    private String corTemaHex = "#1B5E3A";

    @Column(name = "ativo", nullable = false)
    private Boolean ativo = Boolean.TRUE;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        if (this.turnoPadrao == null) {
            this.turnoPadrao = TurnoEnum.NOTURNO;
        }
        if (this.totalPeriodos == null) {
            this.totalPeriodos = 6;
        }
        if (this.cargaHorariaTotal == null) {
            this.cargaHorariaTotal = 2400;
        }
        if (this.cargaHorariaEstagio == null) {
            this.cargaHorariaEstagio = 0;
        }
        if (this.cargaHorariaAtividadesComplementares == null) {
            this.cargaHorariaAtividadesComplementares = 0;
        }
        if (this.exigeTcc == null) {
            this.exigeTcc = Boolean.FALSE;
        }
        if (this.corTemaHex == null || this.corTemaHex.isBlank()) {
            this.corTemaHex = "#1B5E3A";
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

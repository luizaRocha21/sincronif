package br.com.ifba.modalidade.entity;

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
 * Entidade que representa uma modalidade de ensino ofertada no campus (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "modalidades_ensino")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ModalidadeEnsino extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "codigo", nullable = false, unique = true, length = 40)
    private String codigo;

    @Column(name = "nome", nullable = false, length = 120)
    private String nome;

    @Column(name = "nivel_ensino", nullable = false, length = 60)
    private String nivelEnsino;

    @Column(name = "regime_padrao", nullable = false, length = 40)
    private String regimePadrao = "SEMESTRAL";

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
        if (this.regimePadrao == null || this.regimePadrao.isBlank()) {
            this.regimePadrao = "SEMESTRAL";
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

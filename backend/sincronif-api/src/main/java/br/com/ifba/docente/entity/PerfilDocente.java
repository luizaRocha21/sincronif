package br.com.ifba.docente.entity;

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
 * Entidade que representa o perfil docente vinculado a um usuário (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "perfis_docente")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class PerfilDocente extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "usuario_id", nullable = false, unique = true)
    private Long usuarioId;

    @Column(name = "siape", unique = true, length = 30)
    private String siape;

    @Column(name = "titulacao", length = 60)
    private String titulacao;

    @Column(name = "area_atuacao", length = 140)
    private String areaAtuacao;

    @Column(name = "regime_trabalho", length = 30)
    private String regimeTrabalho = "DE";

    @Column(name = "sala_atendimento", length = 60)
    private String salaAtendimento;

    @Column(name = "lattes_url", columnDefinition = "TEXT")
    private String lattesUrl;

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
        if (this.regimeTrabalho == null || this.regimeTrabalho.isBlank()) {
            this.regimeTrabalho = "DE";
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

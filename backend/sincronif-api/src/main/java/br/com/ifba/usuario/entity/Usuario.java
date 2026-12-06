package br.com.ifba.usuario.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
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
 * Entidade que representa um usuário autenticado no sistema SincronIF (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "usuarios")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class Usuario extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "login", nullable = false, unique = true, length = 100)
    private String login;

    @Column(name = "email", nullable = false, unique = true, length = 160)
    private String email;

    @Column(name = "hash_acesso", nullable = false, length = 255)
    private String hashAcesso;

    @Column(name = "nome_completo", nullable = false, length = 160)
    private String nomeCompleto;

    @Column(name = "nome_exibicao", length = 80)
    private String nomeExibicao;

    @Enumerated(EnumType.STRING)
    @Column(name = "papel_principal", nullable = false, length = 40)
    private PapelUsuarioEnum papelPrincipal;

    @Column(name = "telefone_whatsapp", length = 25)
    private String telefoneWhatsapp;

    @Column(name = "avatar_url")
    private String avatarUrl;

    @Column(name = "ativo", nullable = false)
    private Boolean ativo = Boolean.TRUE;

    @Column(name = "ultimo_login_em")
    private OffsetDateTime ultimoLoginEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        if (this.ativo == null) {
            this.ativo = Boolean.TRUE;
        }
        if (this.papelPrincipal == null) {
            this.papelPrincipal = PapelUsuarioEnum.ESTUDANTE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }
}

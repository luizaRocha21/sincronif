package br.com.ifba.ia.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.Locale;

/**
 * Entidade JPA que persiste resumos ancorados e simulados interativos gerados pela IA
 * e salvos individualmente pelo usuário autenticado na tabela {@code estudos_ia_salvos}
 * (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "estudos_ia_salvos")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class EstudoIASalvo extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @Column(name = "disciplina_nome", length = 180)
    private String disciplinaNome;

    @Column(name = "tipo", nullable = false, length = 30)
    private String tipo;

    @Column(name = "topico_foco", length = 300)
    private String topicoFoco;

    @Column(name = "titulo", nullable = false, length = 255)
    private String titulo;

    @Column(name = "conteudo_json", nullable = false, columnDefinition = "TEXT")
    private String conteudoJson;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @PrePersist
    protected void onCreate() {
        if (this.criadoEm == null) {
            this.criadoEm = OffsetDateTime.now();
        }
        if (this.tipo != null) {
            this.tipo = this.tipo.trim().toUpperCase(Locale.ROOT);
        }
    }
}

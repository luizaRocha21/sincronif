package br.com.ifba.negociacao.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Entidade que representa uma mensagem ou contraproposta oficial registrada dentro de uma
 * thread de {@link NegociacaoConflito} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "mensagens_negociacao")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class MensagemNegociacao extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "negociacao_conflito_id", nullable = false)
    private Long negociacaoConflitoId;

    @Column(name = "autor_usuario_id", nullable = false)
    private Long autorUsuarioId;

    @Column(name = "conteudo", nullable = false, columnDefinition = "TEXT")
    private String conteudo;

    @Column(name = "data_proposta_alternativa")
    private LocalDate dataPropostaAlternativa;

    @Column(name = "eh_proposta_oficial", nullable = false)
    private Boolean ehPropostaOficial = Boolean.FALSE;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @PrePersist
    protected void onCreate() {
        this.criadoEm = OffsetDateTime.now();
        if (this.ehPropostaOficial == null) {
            this.ehPropostaOficial = Boolean.FALSE;
        }
    }
}

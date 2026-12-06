package br.com.ifba.negociacao.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.infrastructure.enums.StatusNegociacaoConflitoEnum;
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

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Entidade que representa uma thread contextualizada de negociação de conflito de eventos
 * acadêmicos aberta quando um evento entra em {@code EM_ALINHAMENTO} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "negociacoes_conflito")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class NegociacaoConflito extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "curso_id", nullable = false)
    private Long cursoId;

    @Column(name = "turma_base_id")
    private Long turmaBaseId;

    @Column(name = "evento_principal_id", nullable = false)
    private Long eventoPrincipalId;

    @Column(name = "evento_conflitante_id")
    private Long eventoConflitanteId;

    @Column(name = "iniciada_por_usuario_id", nullable = false)
    private Long iniciadaPorUsuarioId;

    @Column(name = "mediador_usuario_id")
    private Long mediadorUsuarioId;

    @Column(name = "data_conflito", nullable = false)
    private LocalDate dataConflito;

    @Column(name = "nova_data_proposta")
    private LocalDate novaDataProposta;

    @Column(name = "motivo_conflito", nullable = false, columnDefinition = "TEXT")
    private String motivoConflito;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 35)
    private StatusNegociacaoConflitoEnum status = StatusNegociacaoConflitoEnum.ABERTA;

    @Column(name = "resolvida_em")
    private OffsetDateTime resolvidaEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        if (this.status == null) {
            this.status = StatusNegociacaoConflitoEnum.ABERTA;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }
}

package br.com.ifba.mandatoda.entity;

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

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Entidade que representa um mandato do Diretório Acadêmico (DA) vinculado ao
 * perfil estudantil existente, com expiração automática via {@link #estaVigente()}
 * sem necessidade de duplicação de conta (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "mandatos_da")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class MandatoDA extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "perfil_estudante_id", nullable = false)
    private Long perfilEstudanteId;

    @Column(name = "curso_id", nullable = false)
    private Long cursoId;

    @Column(name = "nome_gestao", nullable = false, length = 120)
    private String nomeGestao;

    @Column(name = "cargo", nullable = false, length = 80)
    private String cargo;

    @Column(name = "data_inicio", nullable = false)
    private LocalDate dataInicio;

    @Column(name = "data_fim", nullable = false)
    private LocalDate dataFim;

    @Column(name = "ativo", nullable = false)
    private Boolean ativo = Boolean.TRUE;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    /**
     * Verifica dinamicamente se o mandato está vigente na data atual,
     * expirando permissões de DA automaticamente após {@code dataFim}.
     *
     * @return {@code true} se ativo e dentro do intervalo [dataInicio, dataFim].
     */
    public boolean estaVigente() {
        return estaVigente(LocalDate.now());
    }

    /**
     * Verifica se o mandato está vigente em uma data de referência específica.
     *
     * @param dataReferencia Data para validação de vigência.
     * @return {@code true} se ativo e {@code dataReferencia} estiver entre início e fim (inclusive).
     */
    public boolean estaVigente(LocalDate dataReferencia) {
        if (!Boolean.TRUE.equals(this.ativo)
                || this.dataInicio == null
                || this.dataFim == null
                || dataReferencia == null) {
            return false;
        }
        return !dataReferencia.isBefore(this.dataInicio) && !dataReferencia.isAfter(this.dataFim);
    }

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        if (this.ativo == null) {
            this.ativo = Boolean.TRUE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }
}

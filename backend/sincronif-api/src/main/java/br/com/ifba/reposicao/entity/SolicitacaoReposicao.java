package br.com.ifba.reposicao.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.infrastructure.enums.ClassificacaoSlotEnum;
import br.com.ifba.infrastructure.enums.StatusFluxoAprovacaoEnum;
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
 * Entidade que representa uma solicitação formal de reposição de aula para slots
 * classificados no nível {@code AMARELO}, vinculando a sessão de aula gerada em
 * {@code sessaoGeradaId} após aprovação ou aceite do acordo (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "solicitacoes_reposicao")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class SolicitacaoReposicao extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "curso_id", nullable = false)
    private Long cursoId;

    @Column(name = "oferta_disciplina_id", nullable = false)
    private Long ofertaDisciplinaId;

    @Column(name = "sessao_aula_perdida_id")
    private Long sessaoAulaPerdidaId;

    @Column(name = "sessao_aula_gerada_id")
    private Long sessaoGeradaId;

    @Column(name = "docente_solicitante_id", nullable = false)
    private Long docenteSolicitanteId;

    @Column(name = "representante_validador_id")
    private Long representanteValidadorId;

    @Column(name = "coordenador_aprovador_id")
    private Long coordenadorAprovadorId;

    @Column(name = "data_sugerida", nullable = false)
    private LocalDate dataSugerida;

    @Column(name = "faixa_horario_sugerida_id", nullable = false)
    private Long faixaHorarioSugeridaId;

    @Enumerated(EnumType.STRING)
    @Column(name = "classificacao_slot", nullable = false, length = 20)
    private ClassificacaoSlotEnum classificacaoSlot = ClassificacaoSlotEnum.AMARELO;

    @Column(name = "score_slot")
    private Integer scoreSlot;

    @Column(name = "justificativa", nullable = false, columnDefinition = "TEXT")
    private String justificativa;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 35)
    private StatusFluxoAprovacaoEnum status = StatusFluxoAprovacaoEnum.PENDENTE_TURMA;

    @Column(name = "votos_favoraveis_turma", nullable = false)
    private Integer votosFavoraveisTurma = 0;

    @Column(name = "votos_contrarios_turma", nullable = false)
    private Integer votosContrariosTurma = 0;

    @Column(name = "parecer_final", columnDefinition = "TEXT")
    private String parecerFinal;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        if (this.classificacaoSlot == null) {
            this.classificacaoSlot = ClassificacaoSlotEnum.AMARELO;
        }
        if (this.status == null) {
            this.status = StatusFluxoAprovacaoEnum.PENDENTE_TURMA;
        }
        if (this.votosFavoraveisTurma == null) {
            this.votosFavoraveisTurma = 0;
        }
        if (this.votosContrariosTurma == null) {
            this.votosContrariosTurma = 0;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }
}

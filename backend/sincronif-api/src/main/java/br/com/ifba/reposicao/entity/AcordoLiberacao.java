package br.com.ifba.reposicao.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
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
 * Entidade que representa um acordo de liberação ou troca de horário para viabilizar
 * opções nível {@code AMARELO} de reposição; ao ser aceito, gera automaticamente a
 * {@code SessaoAula} do tipo {@code REPOSICAO} e vincula em {@code sessaoGeradaId}
 * (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "acordos_liberacao")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class AcordoLiberacao extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "curso_id", nullable = false)
    private Long cursoId;

    @Column(name = "solicitacao_reposicao_id")
    private Long solicitacaoReposicaoId;

    @Column(name = "sessao_aula_id", nullable = false)
    private Long sessaoAulaId;

    @Column(name = "sessao_gerada_id")
    private Long sessaoGeradaId;

    @Column(name = "docente_cedente_id", nullable = false)
    private Long docenteCedenteId;

    @Column(name = "docente_receptor_id")
    private Long docenteReceptorId;

    @Column(name = "representante_turma_id")
    private Long representanteTurmaId;

    @Column(name = "data_acordo", nullable = false)
    private LocalDate dataAcordo;

    @Column(name = "faixa_horario_reposicao_id")
    private Long faixaHorarioReposicaoId;

    @Column(name = "tipo_acordo", nullable = false, length = 60)
    private String tipoAcordo = "LIBERACAO_HORARIO";

    @Column(name = "atividade_compensatoria", columnDefinition = "TEXT")
    private String atividadeCompensatoria;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 35)
    private StatusFluxoAprovacaoEnum status = StatusFluxoAprovacaoEnum.PENDENTE_TURMA;

    @Column(name = "assinado_docente_em")
    private OffsetDateTime assinadoDocenteEm;

    @Column(name = "assinado_representante_em")
    private OffsetDateTime assinadoRepresentanteEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        if (this.tipoAcordo == null || this.tipoAcordo.isBlank()) {
            this.tipoAcordo = "LIBERACAO_HORARIO";
        }
        if (this.status == null) {
            this.status = StatusFluxoAprovacaoEnum.PENDENTE_TURMA;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }
}

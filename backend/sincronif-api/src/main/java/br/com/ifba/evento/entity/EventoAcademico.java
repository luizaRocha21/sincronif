package br.com.ifba.evento.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Entidade que representa um evento acadêmico nas Camadas 1 (GERAL_CAMPUS),
 * 2B (GERAL_CURSO) e 3 (DISCIPLINA), com suporte a propagação automática para a
 * Camada 2B, extensão de prova (+20/+30 min) e soft delete via {@code excluidoEm}
 * (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "eventos_academicos")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class EventoAcademico extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "curso_id")
    private Long cursoId;

    @Column(name = "oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @Column(name = "turma_base_id")
    private Long turmaBaseId;

    @Column(name = "criado_por_usuario_id", nullable = false)
    private Long criadoPorUsuarioId;

    @Enumerated(EnumType.STRING)
    @Column(name = "camada", nullable = false, length = 30)
    private CamadaEventoEnum camada = CamadaEventoEnum.DISCIPLINA;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_evento", nullable = false, length = 40)
    private TipoEventoAcademicoEnum tipoEvento = TipoEventoAcademicoEnum.PROVA_PRESENCIAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private StatusEventoAcademicoEnum status = StatusEventoAcademicoEnum.PREVISTO;

    @Column(name = "titulo", nullable = false, length = 180)
    private String titulo;

    @Column(name = "descricao", columnDefinition = "TEXT")
    private String descricao;

    @Column(name = "data_evento", nullable = false)
    private LocalDate dataEvento;

    @Column(name = "faixa_horario_id")
    private Long faixaHorarioId;

    @Column(name = "peso_nota", precision = 4, scale = 2)
    private BigDecimal pesoNota;

    @Column(name = "local_evento", length = 120)
    private String localEvento;

    @Column(name = "impacta_outros_horarios", nullable = false)
    private Boolean impactaOutrosHorarios = Boolean.FALSE;

    @Column(name = "minutos_extensao_prova", nullable = false)
    private Integer minutosExtensaoProva = 0;

    @Column(name = "possui_conflito_detectado", nullable = false)
    private Boolean possuiConflitoDetectado = Boolean.FALSE;

    @Column(name = "excluido_em")
    private OffsetDateTime excluidoEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        if (this.camada == null) {
            this.camada = CamadaEventoEnum.DISCIPLINA;
        }
        if (this.tipoEvento == null) {
            this.tipoEvento = TipoEventoAcademicoEnum.PROVA_PRESENCIAL;
        }
        if (this.status == null) {
            this.status = StatusEventoAcademicoEnum.PREVISTO;
        }
        if (this.impactaOutrosHorarios == null) {
            this.impactaOutrosHorarios = Boolean.FALSE;
        }
        if (this.minutosExtensaoProva == null) {
            this.minutosExtensaoProva = 0;
        }
        if (this.possuiConflitoDetectado == null) {
            this.possuiConflitoDetectado = Boolean.FALSE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }

    public boolean estaExcluido() {
        return this.excluidoEm != null;
    }

    public boolean ehProva() {
        return this.tipoEvento == TipoEventoAcademicoEnum.PROVA_PRESENCIAL;
    }

    public boolean propagaParaCamada2B() {
        return this.camada == CamadaEventoEnum.DISCIPLINA
                && (ehProva() || Boolean.TRUE.equals(this.impactaOutrosHorarios));
    }
}

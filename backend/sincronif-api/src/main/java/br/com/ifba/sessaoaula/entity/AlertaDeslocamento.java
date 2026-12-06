package br.com.ifba.sessaoaula.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.infrastructure.enums.NivelAlertaDeslocamentoEnum;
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
import java.time.LocalTime;
import java.time.OffsetDateTime;

/**
 * Entidade 1:1 com SessaoAula que armazena exclusivamente contagens agregadas de deslocamento
 * intermunicipal e o menor horário de saída, em conformidade estrita com a LGPD (sem PII individual).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "alertas_deslocamento")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class AlertaDeslocamento extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "sessao_aula_id", nullable = false, unique = true)
    private Long sessaoAulaId;

    @Column(name = "curso_id", nullable = false)
    private Long cursoId;

    @Column(name = "data_referencia", nullable = false)
    private LocalDate dataReferencia;

    @Enumerated(EnumType.STRING)
    @Column(name = "nivel_alerta", nullable = false, length = 40)
    private NivelAlertaDeslocamentoEnum nivelAlerta = NivelAlertaDeslocamentoEnum.NORMAL;

    @Column(name = "qtd_alunos_total", nullable = false)
    private Integer qtdAlunosTotal = 0;

    @Column(name = "qtd_alunos_deslocamento", nullable = false)
    private Integer qtdAlunosDeslocamento = 0;

    @Column(name = "qtd_alunos_aula_unica", nullable = false)
    private Integer qtdAlunosAulaUnica = 0;

    @Column(name = "menor_horario_saida")
    private LocalTime menorHorarioSaida;

    @Column(name = "menor_saida_aula_unica")
    private LocalTime menorSaidaAulaUnica;

    @Column(name = "notificacao_disparada", nullable = false)
    private Boolean notificacaoDisparada = Boolean.FALSE;

    @Column(name = "disparado_em")
    private OffsetDateTime disparadoEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        if (this.nivelAlerta == null) {
            this.nivelAlerta = NivelAlertaDeslocamentoEnum.NORMAL;
        }
        if (this.qtdAlunosTotal == null) {
            this.qtdAlunosTotal = 0;
        }
        if (this.qtdAlunosDeslocamento == null) {
            this.qtdAlunosDeslocamento = 0;
        }
        if (this.qtdAlunosAulaUnica == null) {
            this.qtdAlunosAulaUnica = 0;
        }
        if (this.notificacaoDisparada == null) {
            this.notificacaoDisparada = Boolean.FALSE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }
}

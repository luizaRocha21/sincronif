package br.com.ifba.pessoal.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.infrastructure.enums.CategoriaEventoPessoalEnum;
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
import java.time.LocalTime;
import java.time.OffsetDateTime;

/**
 * Entidade que representa um evento privado da Camada 4 (agenda pessoal isolada por usuário),
 * suportando compromissos gerais, marcos de TCC, registro de horas de estágio e atividades
 * complementares, além de blocos de estudo editáveis gerados pela IA (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "eventos_pessoais")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class EventoPessoal extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "periodo_letivo_id")
    private Long periodoLetivoId;

    @Column(name = "oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @Enumerated(EnumType.STRING)
    @Column(name = "categoria", nullable = false, length = 35)
    private CategoriaEventoPessoalEnum categoria = CategoriaEventoPessoalEnum.GERAL;

    @Column(name = "codigo_marco_tcc", length = 40)
    private String codigoMarcoTcc;

    @Column(name = "titulo", nullable = false, length = 160)
    private String titulo;

    @Column(name = "descricao", columnDefinition = "TEXT")
    private String descricao;

    @Column(name = "data_evento", nullable = false)
    private LocalDate dataEvento;

    @Column(name = "hora_inicio")
    private LocalTime horaInicio;

    @Column(name = "hora_fim")
    private LocalTime horaFim;

    @Column(name = "carga_horaria_horas", precision = 6, scale = 2)
    private BigDecimal cargaHorariaHoras;

    @Column(name = "lembrete_minutos_antes")
    private Integer lembreteMinutosAntes = 30;

    @Column(name = "gerado_por_ia", nullable = false)
    private Boolean geradoPorIa = Boolean.FALSE;

    @Column(name = "editavel", nullable = false)
    private Boolean editavel = Boolean.TRUE;

    @Column(name = "concluido", nullable = false)
    private Boolean concluido = Boolean.FALSE;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        if (this.categoria == null) {
            this.categoria = CategoriaEventoPessoalEnum.GERAL;
        }
        if (this.lembreteMinutosAntes == null) {
            this.lembreteMinutosAntes = 30;
        }
        if (this.geradoPorIa == null) {
            this.geradoPorIa = Boolean.FALSE;
        }
        if (this.editavel == null) {
            this.editavel = Boolean.TRUE;
        }
        if (this.concluido == null) {
            this.concluido = Boolean.FALSE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }

    /**
     * Verifica se este compromisso pessoal se sobrepõe ao intervalo informado, sem expor
     * título ou descrição privada (LGPD). Compromissos sem hora início/fim configurada são
     * tratados como bloqueio do dia inteiro.
     *
     * @param inicioSlot Início da faixa horária avaliada.
     * @param fimSlot Fim da faixa horária avaliada.
     * @return {@code true} se houver sobreposição ativa.
     */
    public boolean sobrepoeIntervalo(LocalTime inicioSlot, LocalTime fimSlot) {
        if (Boolean.TRUE.equals(this.concluido)) {
            return false;
        }
        if (this.horaInicio == null || this.horaFim == null || inicioSlot == null || fimSlot == null) {
            return true;
        }
        return this.horaInicio.isBefore(fimSlot) && this.horaFim.isAfter(inicioSlot);
    }
}

package br.com.ifba.sessaoaula.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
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
 * Entidade que representa uma sessão diária de aula gerada a partir de uma oferta de disciplina (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "sessoes_aula")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class SessaoAula extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "curso_id", nullable = false)
    private Long cursoId;

    @Column(name = "oferta_disciplina_id", nullable = false)
    private Long ofertaDisciplinaId;

    @Column(name = "horario_oferta_id")
    private Long horarioOfertaId;

    @Column(name = "faixa_horario_id", nullable = false)
    private Long faixaHorarioId;

    @Column(name = "docente_efetivo_id", nullable = false)
    private Long docenteEfetivoId;

    @Column(name = "data_aula", nullable = false)
    private LocalDate dataAula;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    private StatusSessaoAulaEnum status = StatusSessaoAulaEnum.CONFIRMADA;

    @Column(name = "conteudo_programatico", length = 255)
    private String conteudoProgramatico;

    @Column(name = "observacao_estudantes", columnDefinition = "TEXT")
    private String observacaoEstudantes;

    @Column(name = "sala_utilizada", length = 80)
    private String salaUtilizada;

    @Column(name = "motivo_alteracao", columnDefinition = "TEXT")
    private String motivoAlteracao;

    @Column(name = "comentario_docente", columnDefinition = "TEXT")
    private String comentarioDocente;

    @Column(name = "confirmada_pelo_docente", nullable = false)
    private Boolean confirmadaPeloDocente = Boolean.TRUE;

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
        if (this.status == null) {
            this.status = StatusSessaoAulaEnum.PENDENTE;
        }
        if (this.confirmadaPeloDocente == null) {
            this.confirmadaPeloDocente = Boolean.valueOf(this.status == StatusSessaoAulaEnum.CONFIRMADA);
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }

    public boolean estaExcluida() {
        return this.excluidoEm != null;
    }
}

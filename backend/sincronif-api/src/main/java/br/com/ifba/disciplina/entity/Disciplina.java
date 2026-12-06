package br.com.ifba.disciplina.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Entidade que representa uma disciplina da matriz curricular de um curso (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "disciplinas")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class Disciplina extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "curso_id", nullable = false)
    private Long cursoId;

    @Column(name = "codigo", nullable = false, unique = true, length = 30)
    private String codigo;

    @Column(name = "sigla", nullable = false, length = 20)
    private String sigla;

    @Column(name = "nome", nullable = false, length = 160)
    private String nome;

    @Column(name = "semestre_ideal", nullable = false)
    private Integer semestreIdeal;

    @Column(name = "carga_horaria_total", nullable = false)
    private Integer cargaHorariaTotal;

    @Column(name = "carga_horaria_teorica", nullable = false)
    private Integer cargaHorariaTeorica = 0;

    @Column(name = "carga_horaria_pratica", nullable = false)
    private Integer cargaHorariaPratica = 0;

    @Column(name = "optativa", nullable = false)
    private Boolean optativa = Boolean.FALSE;

    @Column(name = "ementa", columnDefinition = "TEXT")
    private String ementa;

    @Column(name = "objetivos", columnDefinition = "TEXT")
    private String objetivos;

    @Column(name = "bibliografia_basica", columnDefinition = "TEXT")
    private String bibliografiaBasica;

    @Column(name = "bibliografia_complementar", columnDefinition = "TEXT")
    private String bibliografiaComplementar;

    @Column(name = "ativa", nullable = false)
    private Boolean ativa = Boolean.TRUE;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    /**
     * Identificadores das disciplinas pré-requisito (relação N:N persistida em disciplinas_prerequisitos).
     */
    @Transient
    private Set<Long> preRequisitosIds = new LinkedHashSet<>();

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        if (this.cargaHorariaTeorica == null) {
            this.cargaHorariaTeorica = 0;
        }
        if (this.cargaHorariaPratica == null) {
            this.cargaHorariaPratica = 0;
        }
        if (this.optativa == null) {
            this.optativa = Boolean.FALSE;
        }
        if (this.ativa == null) {
            this.ativa = Boolean.TRUE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }
}

package br.com.ifba.estudante.entity;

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

import java.time.LocalTime;
import java.time.OffsetDateTime;

/**
 * Entidade que representa o perfil estudantil, incluindo metadados de deslocamento
 * intermunicipal e apoio pedagógico protegidos pela LGPD (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "perfis_estudante")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class PerfilEstudante extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "usuario_id", nullable = false, unique = true)
    private Long usuarioId;

    @Column(name = "curso_id", nullable = false)
    private Long cursoId;

    @Column(name = "turma_base_id")
    private Long turmaBaseId;

    @Column(name = "matricula_suap", nullable = false, unique = true, length = 40)
    private String matriculaSuap;

    @Column(name = "semestre_ingresso", nullable = false, length = 15)
    private String semestreIngresso;

    @Column(name = "semestre_atual", nullable = false)
    private Integer semestreAtual = 1;

    @Column(name = "cidade_residencia", nullable = false, length = 100)
    private String cidadeResidencia = "Irecê";

    @Column(name = "utiliza_transporte_intermunicipal", nullable = false)
    private Boolean utilizaTransporteIntermunicipal = Boolean.FALSE;

    @Column(name = "tempo_medio_deslocamento_min", nullable = false)
    private Integer tempoMedioDeslocamentoMin = 15;

    @Column(name = "horario_saida_casa")
    private LocalTime horarioSaidaCasa;

    @Column(name = "meio_transporte", length = 60)
    private String meioTransporte;

    @Column(name = "acompanhamento_napne", nullable = false)
    private Boolean acompanhamentoNapne = Boolean.FALSE;

    @Column(name = "janelas_estudo_json", columnDefinition = "TEXT")
    private String janelasEstudoJson;

    @Column(name = "eh_representante_turma", nullable = false)
    private Boolean ehRepresentanteTurma = Boolean.FALSE;

    @Column(name = "ativo", nullable = false)
    private Boolean ativo = Boolean.TRUE;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        if (this.semestreAtual == null) {
            this.semestreAtual = 1;
        }
        if (this.cidadeResidencia == null || this.cidadeResidencia.isBlank()) {
            this.cidadeResidencia = "Irecê";
        }
        if (this.utilizaTransporteIntermunicipal == null) {
            this.utilizaTransporteIntermunicipal = Boolean.FALSE;
        }
        if (this.tempoMedioDeslocamentoMin == null) {
            this.tempoMedioDeslocamentoMin = 15;
        }
        if (this.acompanhamentoNapne == null) {
            this.acompanhamentoNapne = Boolean.FALSE;
        }
        if (this.ehRepresentanteTurma == null) {
            this.ehRepresentanteTurma = Boolean.FALSE;
        }
        if (this.ativo == null) {
            this.ativo = Boolean.TRUE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }
}

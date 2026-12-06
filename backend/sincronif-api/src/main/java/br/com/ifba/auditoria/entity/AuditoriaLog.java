package br.com.ifba.auditoria.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Entidade imutável de trilha de auditoria institucional do SincronIF (padrão PRG04).
 * Exposta apenas para consulta paginada somente leitura via API REST.
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(name = "auditoria_logs")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class AuditoriaLog extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "usuario_id")
    private Long usuarioId;

    @Column(name = "curso_id")
    private Long cursoId;

    @Column(name = "modalidade_id")
    private Long modalidadeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "acao", nullable = false, length = 50)
    private AcaoAuditoriaEnum acao;

    @Column(name = "entidade_afetada", nullable = false, length = 80)
    private String entidadeAfetada;

    @Column(name = "registro_afetado_id")
    private Long registroAfetadoId;

    @Column(name = "dados_anteriores", columnDefinition = "jsonb")
    private String dadosAnteriores;

    @Column(name = "dados_novos", columnDefinition = "jsonb")
    private String dadosNovos;

    @Column(name = "ip_origem", length = 45)
    private String ipOrigem;

    @Column(name = "data_ocorrencia", nullable = false, updatable = false)
    private LocalDate dataOcorrencia;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @PrePersist
    protected void onCreate() {
        if (this.dataOcorrencia == null) {
            this.dataOcorrencia = LocalDate.now();
        }
        if (this.criadoEm == null) {
            this.criadoEm = OffsetDateTime.now();
        }
    }
}

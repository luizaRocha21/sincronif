package br.com.ifba.material.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.infrastructure.enums.TipoMaterialClassroomEnum;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * Entidade que representa um material didático, aviso ou atividade sincronizada do
 * Google Classroom para uma oferta de disciplina, com chave composta única
 * {@code (oferta_disciplina_id, external_activity_id)} e vetor semântico pgvector (768d)
 * gerenciado via SQL nativo (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Entity
@Table(
        name = "materiais_classroom",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_material_oferta_external_activity",
                columnNames = {"oferta_disciplina_id", "external_activity_id"}
        )
)
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class MaterialClassroom extends PersistenceEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "oferta_disciplina_id", nullable = false)
    private Long ofertaDisciplinaId;

    @Column(name = "external_activity_id", nullable = false, length = 140)
    private String externalActivityId;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_material", nullable = false, length = 40)
    private TipoMaterialClassroomEnum tipoMaterial = TipoMaterialClassroomEnum.MATERIAL_APOIO;

    @Column(name = "titulo", nullable = false, length = 255)
    private String titulo;

    @Column(name = "conteudo_extraido", nullable = false, columnDefinition = "TEXT")
    private String conteudoExtraido;

    @Column(name = "resumo_ia", columnDefinition = "TEXT")
    private String resumoIa;

    @Column(name = "url_original", columnDefinition = "TEXT")
    private String urlOriginal;

    @Column(name = "storage_bucket_path", columnDefinition = "TEXT")
    private String storageBucketPath;

    @Column(name = "data_publicacao_origem")
    private OffsetDateTime dataPublicacaoOrigem;

    @Column(name = "data_entrega_limite")
    private OffsetDateTime dataEntregaLimite;

    @Column(name = "sincronizado_em", nullable = false, updatable = false)
    private OffsetDateTime sincronizadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    /**
     * Indicador transitório de presença do embedding pgvector ({@code embedding_vetorial IS NOT NULL}).
     * A coluna {@code VECTOR(768)} é manipulada exclusivamente por consultas nativas parametrizadas
     * para compatibilidade total com Hibernate {@code ddl-auto=validate}.
     */
    @Transient
    private Boolean embeddingIndexado;

    @PrePersist
    protected void onCreate() {
        final OffsetDateTime agora = OffsetDateTime.now();
        this.sincronizadoEm = agora;
        this.atualizadoEm = agora;
        if (this.tipoMaterial == null) {
            this.tipoMaterial = TipoMaterialClassroomEnum.MATERIAL_APOIO;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.atualizadoEm = OffsetDateTime.now();
    }
}

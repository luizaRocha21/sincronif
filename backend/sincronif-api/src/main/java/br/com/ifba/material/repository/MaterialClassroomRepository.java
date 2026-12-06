package br.com.ifba.material.repository;

import br.com.ifba.infrastructure.enums.TipoMaterialClassroomEnum;
import br.com.ifba.material.entity.MaterialClassroom;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para {@link MaterialClassroom}, incluindo deduplicação
 * por {@code (oferta_disciplina_id, external_activity_id)}, indexação vetorial única
 * por oferta de disciplina e busca semântica nativa pgvector com operador {@code <->}
 * (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface MaterialClassroomRepository extends JpaRepository<MaterialClassroom, Long> {

    Optional<MaterialClassroom> findByOfertaDisciplinaIdAndExternalActivityId(
            Long ofertaDisciplinaId, String externalActivityId);

    boolean existsByOfertaDisciplinaIdAndExternalActivityId(
            Long ofertaDisciplinaId, String externalActivityId);

    boolean existsByOfertaDisciplinaIdAndExternalActivityIdAndIdNot(
            Long ofertaDisciplinaId, String externalActivityId, Long id);

    Page<MaterialClassroom> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable);

    Page<MaterialClassroom> findByOfertaDisciplinaIdAndTipoMaterial(
            Long ofertaDisciplinaId, TipoMaterialClassroomEnum tipoMaterial, Pageable pageable);

    Page<MaterialClassroom> findByTipoMaterial(TipoMaterialClassroomEnum tipoMaterial, Pageable pageable);

    List<MaterialClassroom> findByOfertaDisciplinaIdInAndDataEntregaLimiteBetweenOrderByDataEntregaLimiteAsc(
            Collection<Long> ofertaDisciplinaIds, OffsetDateTime inicio, OffsetDateTime fim);

    /**
     * Verifica se o material já possui embedding vetorial persistido no banco.
     */
    @Query(
            value = "SELECT (embedding_vetorial IS NOT NULL) FROM materiais_classroom WHERE id = :id",
            nativeQuery = true
    )
    Boolean possuiEmbeddingIndexado(@Param("id") Long id);

    /**
     * Retorna os {@code external_activity_id} de uma oferta que já possuem embedding indexado,
     * evitando re-indexação redundante durante sincronizações repetidas da mesma oferta.
     */
    @Query(
            value = """
                    SELECT m.external_activity_id
                    FROM materiais_classroom m
                    WHERE m.oferta_disciplina_id = :ofertaDisciplinaId
                      AND m.embedding_vetorial IS NOT NULL
                    """,
            nativeQuery = true
    )
    List<String> findExternalActivityIdsComEmbeddingPorOferta(
            @Param("ofertaDisciplinaId") Long ofertaDisciplinaId);

    /**
     * Retorna os IDs dos materiais da lista informada que já possuem embedding indexado.
     */
    @Query(
            value = """
                    SELECT m.id
                    FROM materiais_classroom m
                    WHERE m.id IN (:ids)
                      AND m.embedding_vetorial IS NOT NULL
                    """,
            nativeQuery = true
    )
    List<Long> findIdsComEmbeddingIndexado(@Param("ids") Collection<Long> ids);

    /**
     * Indexa o vetor pgvector (768d) atomicamente somente se o material ainda não estiver indexado
     * ({@code embedding_vetorial IS NULL}), garantindo indexação única por oferta de disciplina.
     *
     * @param id Identificador do material.
     * @param embedding Literal pgvector formatado {@code [v1,v2,...,v768]}.
     * @return Quantidade de registros atualizados (1 se indexado agora, 0 se já existia embedding).
     */
    @Modifying
    @Query(
            value = """
                    UPDATE materiais_classroom
                    SET embedding_vetorial = CAST(:embedding AS vector),
                        atualizado_em = NOW()
                    WHERE id = :id
                      AND embedding_vetorial IS NULL
                    """,
            nativeQuery = true
    )
    int indexarEmbeddingSeAusente(@Param("id") Long id, @Param("embedding") String embedding);

    /**
     * Busca semântica nativa pgvector utilizando distância euclidiana ({@code <->})
     * restrita a uma oferta de disciplina específica.
     */
    @Query(
            value = """
                    SELECT m.id AS id,
                           m.oferta_disciplina_id AS ofertaDisciplinaId,
                           m.external_activity_id AS externalActivityId,
                           CAST(m.tipo_material AS VARCHAR) AS tipoMaterial,
                           m.titulo AS titulo,
                           m.conteudo_extraido AS conteudoExtraido,
                           m.resumo_ia AS resumoIa,
                           m.url_original AS urlOriginal,
                           m.storage_bucket_path AS storageBucketPath,
                           m.data_publicacao_origem AS dataPublicacaoOrigem,
                           m.data_entrega_limite AS dataEntregaLimite,
                           m.sincronizado_em AS sincronizadoEm,
                           m.atualizado_em AS atualizadoEm,
                           (m.embedding_vetorial <-> CAST(:queryEmbedding AS vector)) AS distancia
                    FROM materiais_classroom m
                    WHERE m.embedding_vetorial IS NOT NULL
                      AND m.oferta_disciplina_id = :ofertaDisciplinaId
                    ORDER BY m.embedding_vetorial <-> CAST(:queryEmbedding AS vector) ASC
                    LIMIT :limite
                    """,
            nativeQuery = true
    )
    List<MaterialSimilaridadeProjection> buscarSemanticaPorOferta(
            @Param("ofertaDisciplinaId") Long ofertaDisciplinaId,
            @Param("queryEmbedding") String queryEmbedding,
            @Param("limite") int limite);

    /**
     * Busca semântica nativa pgvector utilizando distância euclidiana ({@code <->})
     * filtrada por um conjunto de ofertas de disciplina.
     */
    @Query(
            value = """
                    SELECT m.id AS id,
                           m.oferta_disciplina_id AS ofertaDisciplinaId,
                           m.external_activity_id AS externalActivityId,
                           CAST(m.tipo_material AS VARCHAR) AS tipoMaterial,
                           m.titulo AS titulo,
                           m.conteudo_extraido AS conteudoExtraido,
                           m.resumo_ia AS resumoIa,
                           m.url_original AS urlOriginal,
                           m.storage_bucket_path AS storageBucketPath,
                           m.data_publicacao_origem AS dataPublicacaoOrigem,
                           m.data_entrega_limite AS dataEntregaLimite,
                           m.sincronizado_em AS sincronizadoEm,
                           m.atualizado_em AS atualizadoEm,
                           (m.embedding_vetorial <-> CAST(:queryEmbedding AS vector)) AS distancia
                    FROM materiais_classroom m
                    WHERE m.embedding_vetorial IS NOT NULL
                      AND m.oferta_disciplina_id IN (:ofertaIds)
                    ORDER BY m.embedding_vetorial <-> CAST(:queryEmbedding AS vector) ASC
                    LIMIT :limite
                    """,
            nativeQuery = true
    )
    List<MaterialSimilaridadeProjection> buscarSemanticaPorOfertas(
            @Param("ofertaIds") Collection<Long> ofertaIds,
            @Param("queryEmbedding") String queryEmbedding,
            @Param("limite") int limite);

    /**
     * Busca semântica nativa pgvector utilizando distância euclidiana ({@code <->})
     * restrita aos cursos autorizados para o usuário autenticado.
     */
    @Query(
            value = """
                    SELECT m.id AS id,
                           m.oferta_disciplina_id AS ofertaDisciplinaId,
                           m.external_activity_id AS externalActivityId,
                           CAST(m.tipo_material AS VARCHAR) AS tipoMaterial,
                           m.titulo AS titulo,
                           m.conteudo_extraido AS conteudoExtraido,
                           m.resumo_ia AS resumoIa,
                           m.url_original AS urlOriginal,
                           m.storage_bucket_path AS storageBucketPath,
                           m.data_publicacao_origem AS dataPublicacaoOrigem,
                           m.data_entrega_limite AS dataEntregaLimite,
                           m.sincronizado_em AS sincronizadoEm,
                           m.atualizado_em AS atualizadoEm,
                           (m.embedding_vetorial <-> CAST(:queryEmbedding AS vector)) AS distancia
                    FROM materiais_classroom m
                    INNER JOIN ofertas_disciplina o ON o.id = m.oferta_disciplina_id
                    WHERE m.embedding_vetorial IS NOT NULL
                      AND o.curso_id IN (:cursoIds)
                    ORDER BY m.embedding_vetorial <-> CAST(:queryEmbedding AS vector) ASC
                    LIMIT :limite
                    """,
            nativeQuery = true
    )
    List<MaterialSimilaridadeProjection> buscarSemanticaPorCursos(
            @Param("cursoIds") Collection<Long> cursoIds,
            @Param("queryEmbedding") String queryEmbedding,
            @Param("limite") int limite);

    /**
     * Busca semântica nativa pgvector utilizando distância euclidiana ({@code <->})
     * em todos os materiais indexados do acervo institucional (uso restrito a SUPER_ADMIN).
     */
    @Query(
            value = """
                    SELECT m.id AS id,
                           m.oferta_disciplina_id AS ofertaDisciplinaId,
                           m.external_activity_id AS externalActivityId,
                           CAST(m.tipo_material AS VARCHAR) AS tipoMaterial,
                           m.titulo AS titulo,
                           m.conteudo_extraido AS conteudoExtraido,
                           m.resumo_ia AS resumoIa,
                           m.url_original AS urlOriginal,
                           m.storage_bucket_path AS storageBucketPath,
                           m.data_publicacao_origem AS dataPublicacaoOrigem,
                           m.data_entrega_limite AS dataEntregaLimite,
                           m.sincronizado_em AS sincronizadoEm,
                           m.atualizado_em AS atualizadoEm,
                           (m.embedding_vetorial <-> CAST(:queryEmbedding AS vector)) AS distancia
                    FROM materiais_classroom m
                    WHERE m.embedding_vetorial IS NOT NULL
                    ORDER BY m.embedding_vetorial <-> CAST(:queryEmbedding AS vector) ASC
                    LIMIT :limite
                    """,
            nativeQuery = true
    )
    List<MaterialSimilaridadeProjection> buscarSemanticaGlobal(
            @Param("queryEmbedding") String queryEmbedding,
            @Param("limite") int limite);
}

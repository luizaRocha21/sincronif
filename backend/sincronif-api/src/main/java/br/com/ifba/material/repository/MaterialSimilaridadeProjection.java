package br.com.ifba.material.repository;

import java.time.Instant;

/**
 * Projeção de leitura para resultados de busca semântica nativa pgvector ({@code <->})
 * na tabela {@code materiais_classroom}.
 *
 * @author Equipe SincronIF
 */
public interface MaterialSimilaridadeProjection {

    Long getId();

    Long getOfertaDisciplinaId();

    String getExternalActivityId();

    String getTipoMaterial();

    String getTitulo();

    String getConteudoExtraido();

    String getResumoIa();

    String getUrlOriginal();

    String getStorageBucketPath();

    Instant getDataPublicacaoOrigem();

    Instant getDataEntregaLimite();

    Instant getSincronizadoEm();

    Instant getAtualizadoEm();

    Double getDistancia();
}

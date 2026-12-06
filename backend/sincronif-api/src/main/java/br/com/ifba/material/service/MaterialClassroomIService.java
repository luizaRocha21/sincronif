package br.com.ifba.material.service;

import br.com.ifba.infrastructure.enums.TipoMaterialClassroomEnum;
import br.com.ifba.material.dto.MaterialBuscaSemanticaResponseDto;
import br.com.ifba.material.entity.MaterialClassroom;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Interface de contrato de serviço para gerenciamento de {@link MaterialClassroom},
 * indexação vetorial única por oferta de disciplina e busca semântica nativa pgvector ({@code <->})
 * (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface MaterialClassroomIService {

    Page<MaterialClassroom> findAll(Pageable pageable);

    Page<MaterialClassroom> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable);

    Page<MaterialClassroom> findByTipoMaterial(TipoMaterialClassroomEnum tipoMaterial, Pageable pageable);

    Page<MaterialClassroom> findByOfertaDisciplinaIdAndTipoMaterial(
            Long ofertaDisciplinaId, TipoMaterialClassroomEnum tipoMaterial, Pageable pageable);

    MaterialClassroom findById(Long id);

    MaterialClassroom save(MaterialClassroom material, Long usuarioAutenticadoId);

    void update(MaterialClassroom material, Long usuarioAutenticadoId);

    void delete(Long id, Long usuarioAutenticadoId);

    /**
     * Indexa o embedding vetorial de 768 dimensões para o material somente se ainda não
     * houver vetor gravado ({@code embedding_vetorial IS NULL}), garantindo indexação única.
     *
     * @param materialId Identificador do material.
     * @param usuarioAutenticadoId Identificador do usuário autenticado via JWT.
     * @return Material atualizado com flag {@code embeddingIndexado}.
     */
    MaterialClassroom indexarEmbeddingSeAusente(Long materialId, Long usuarioAutenticadoId);

    /**
     * Executa busca semântica nativa pgvector utilizando o operador de distância {@code <->}.
     *
     * @param consulta Texto natural da dúvida ou termo de busca.
     * @param ofertaDisciplinaId Identificador opcional da oferta para restringir a busca.
     * @param limite Quantidade máxima de resultados (1 a 50; padrão 10).
     * @param usuarioAutenticadoId Identificador do usuário autenticado via JWT.
     * @return Lista ordenada por menor distância L2 ({@code <->}).
     */
    List<MaterialBuscaSemanticaResponseDto> buscarSemantica(
            String consulta, Long ofertaDisciplinaId, Integer limite, Long usuarioAutenticadoId);
}

package br.com.ifba.classroom.service;

import br.com.ifba.material.entity.MaterialClassroom;

import java.util.List;

/**
 * Record interno de retorno da camada de serviço de sincronização do Google Classroom,
 * separado da camada DTO de resposta para mapeamento via {@code ObjectMapperUtil} no Controller (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public record SyncClassroomResultado(
        Long ofertaDisciplinaId,
        String classroomCourseId,
        String canalSincronizacao,
        int totalItensRecebidos,
        int totalMateriaisNovos,
        int totalMateriaisDeduplicados,
        int totalMateriaisAtualizados,
        int totalEmbeddingsIndexados,
        int totalEmbeddingsReaproveitados,
        int totalEmbeddingsPendentes,
        List<MaterialClassroom> materiais,
        List<String> avisos
) {
}

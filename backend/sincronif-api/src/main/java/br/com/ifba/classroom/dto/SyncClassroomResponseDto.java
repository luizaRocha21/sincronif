package br.com.ifba.classroom.dto;

import br.com.ifba.material.dto.MaterialClassroomGetResponseDto;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO de resposta consolidada da sincronização de materiais do Google Classroom
 * (via API OAuth ou extensão do navegador), detalhando deduplicação por
 * {@code (oferta_disciplina_id, external_activity_id)} e indexação única de embeddings
 * por oferta de disciplina (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SyncClassroomResponseDto {

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("classroom_course_id")
    private String classroomCourseId;

    @JsonProperty("canal_sincronizacao")
    private String canalSincronizacao;

    @JsonProperty("total_itens_recebidos")
    private int totalItensRecebidos;

    @JsonProperty("total_materiais_novos")
    private int totalMateriaisNovos;

    @JsonProperty("total_materiais_deduplicados")
    private int totalMateriaisDeduplicados;

    @JsonProperty("total_materiais_atualizados")
    private int totalMateriaisAtualizados;

    @JsonProperty("total_embeddings_indexados")
    private int totalEmbeddingsIndexados;

    @JsonProperty("total_embeddings_reaproveitados")
    private int totalEmbeddingsReaproveitados;

    @JsonProperty("total_embeddings_pendentes")
    private int totalEmbeddingsPendentes;

    @JsonProperty("materiais")
    private List<MaterialClassroomGetResponseDto> materiais = new ArrayList<>();

    @JsonProperty("avisos")
    private List<String> avisos = new ArrayList<>();
}

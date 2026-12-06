package br.com.ifba.material.dto;

import br.com.ifba.infrastructure.enums.TipoMaterialClassroomEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * DTO de resposta para itens retornados pela busca semântica nativa pgvector ({@code <->}),
 * incluindo a distância vetorial calculada e o escore de relevância derivado.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MaterialBuscaSemanticaResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("external_activity_id")
    private String externalActivityId;

    @JsonProperty("tipo_material")
    private TipoMaterialClassroomEnum tipoMaterial;

    @JsonProperty("titulo")
    private String titulo;

    @JsonProperty("conteudo_extraido")
    private String conteudoExtraido;

    @JsonProperty("resumo_ia")
    private String resumoIa;

    @JsonProperty("url_original")
    private String urlOriginal;

    @JsonProperty("storage_bucket_path")
    private String storageBucketPath;

    @JsonProperty("data_publicacao_origem")
    private OffsetDateTime dataPublicacaoOrigem;

    @JsonProperty("data_entrega_limite")
    private OffsetDateTime dataEntregaLimite;

    @JsonProperty("sincronizado_em")
    private OffsetDateTime sincronizadoEm;

    @JsonProperty("atualizado_em")
    private OffsetDateTime atualizadoEm;

    @JsonProperty("distancia_l2")
    private Double distanciaL2;
}

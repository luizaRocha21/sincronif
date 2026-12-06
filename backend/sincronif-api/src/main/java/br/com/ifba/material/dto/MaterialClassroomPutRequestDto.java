package br.com.ifba.material.dto;

import br.com.ifba.infrastructure.enums.TipoMaterialClassroomEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * DTO de entrada para atualização de MaterialClassroom (@NotNull id - padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MaterialClassroomPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador do material é obrigatório para atualização.")
    private Long id;

    @JsonProperty("oferta_disciplina_id")
    @NotNull(message = "O identificador da oferta de disciplina é obrigatório.")
    private Long ofertaDisciplinaId;

    @JsonProperty("external_activity_id")
    @NotBlank(message = "O identificador externo da atividade/material é obrigatório.")
    @Size(max = 140, message = "O identificador externo deve ter no máximo 140 caracteres.")
    private String externalActivityId;

    @JsonProperty("tipo_material")
    @NotNull(message = "O tipo do material é obrigatório.")
    private TipoMaterialClassroomEnum tipoMaterial;

    @JsonProperty("titulo")
    @NotBlank(message = "O título do material é obrigatório.")
    @Size(max = 255, message = "O título do material deve ter no máximo 255 caracteres.")
    private String titulo;

    @JsonProperty("conteudo_extraido")
    @NotBlank(message = "O conteúdo extraído do material é obrigatório.")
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
}

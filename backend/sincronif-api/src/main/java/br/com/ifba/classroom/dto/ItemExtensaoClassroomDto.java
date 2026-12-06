package br.com.ifba.classroom.dto;

import br.com.ifba.infrastructure.enums.TipoMaterialClassroomEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * DTO representando um item individual (aviso, atividade ou material de apoio)
 * capturado pela extensão do navegador no Google Classroom (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ItemExtensaoClassroomDto {

    @JsonProperty("external_activity_id")
    @NotBlank(message = "O identificador externo da atividade/aviso é obrigatório.")
    @Size(max = 140, message = "O identificador externo deve ter no máximo 140 caracteres.")
    private String externalActivityId;

    @JsonProperty("tipo_material")
    private TipoMaterialClassroomEnum tipoMaterial = TipoMaterialClassroomEnum.MATERIAL_APOIO;

    @JsonProperty("titulo")
    @NotBlank(message = "O título do item sincronizado é obrigatório.")
    @Size(max = 255, message = "O título do item deve ter no máximo 255 caracteres.")
    private String titulo;

    @JsonProperty("conteudo_extraido")
    @NotBlank(message = "O conteúdo extraído do item é obrigatório.")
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

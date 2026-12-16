package br.com.ifba.docente.dto;

import br.com.ifba.infrastructure.enums.TipoMaterialClassroomEnum;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * DTO de entrada para publicação de material de aula pelo docente em uma de suas ofertas
 * (persistido na tabela {@code materiais_classroom} e disponível no Resumo Ancorado e Simulado).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DocenteMaterialPostRequestDto {

    @JsonProperty("titulo")
    @NotBlank(message = "O título do material é obrigatório.")
    @Size(max = 255, message = "O título do material deve ter no máximo 255 caracteres.")
    private String titulo;

    @JsonProperty("tipoMaterial")
    @JsonAlias({"tipo_material"})
    private TipoMaterialClassroomEnum tipoMaterial;

    @JsonProperty("conteudoExtraido")
    @JsonAlias({"conteudo_extraido", "descricao", "resumo", "conteudo"})
    @NotBlank(message = "O conteúdo ou resumo do material é obrigatório.")
    @Size(max = 100000, message = "O conteúdo do material deve ter no máximo 100000 caracteres.")
    private String conteudoExtraido;

    @JsonProperty("resumoIa")
    @JsonAlias({"resumo_ia"})
    @Size(max = 20000, message = "O resumo complementar deve ter no máximo 20000 caracteres.")
    private String resumoIa;

    @JsonProperty("urlOriginal")
    @JsonAlias({"url_original"})
    @Size(max = 2048, message = "A URL original deve ter no máximo 2048 caracteres.")
    private String urlOriginal;

    @JsonProperty("dataEntregaLimite")
    @JsonAlias({"data_entrega_limite"})
    private OffsetDateTime dataEntregaLimite;

    @JsonProperty("externalActivityId")
    @JsonAlias({"external_activity_id"})
    @Size(max = 120, message = "O identificador externo deve ter no máximo 120 caracteres.")
    private String externalActivityId;
}

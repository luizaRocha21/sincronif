package br.com.ifba.docente.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para atualização de perfil docente (@NotNull id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PerfilDocentePutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador (id) do perfil docente é obrigatório para atualização.")
    private Long id;

    @JsonProperty("usuarioId")
    @NotNull(message = "O identificador do usuário é obrigatório.")
    private Long usuarioId;

    @JsonProperty("siape")
    @Size(max = 30, message = "A matrícula SIAPE deve ter no máximo 30 caracteres.")
    private String siape;

    @JsonProperty("titulacao")
    @Size(max = 60, message = "A titulação deve ter no máximo 60 caracteres.")
    private String titulacao;

    @JsonProperty("areaAtuacao")
    @Size(max = 140, message = "A área de atuação deve ter no máximo 140 caracteres.")
    private String areaAtuacao;

    @JsonProperty("regimeTrabalho")
    @Size(max = 30, message = "O regime de trabalho deve ter no máximo 30 caracteres.")
    private String regimeTrabalho;

    @JsonProperty("salaAtendimento")
    @Size(max = 60, message = "A sala de atendimento deve ter no máximo 60 caracteres.")
    private String salaAtendimento;

    @JsonProperty("lattesUrl")
    @Pattern(
            regexp = "^$|^https?://.*",
            message = "A URL do currículo Lattes deve iniciar com http:// ou https://."
    )
    private String lattesUrl;

    @JsonProperty("ativo")
    @NotNull(message = "O status ativo/inativo do perfil docente é obrigatório.")
    private Boolean ativo;
}

package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para salvar um resumo ancorado ou simulado interativo gerado pela IA
 * ({@code POST /ia/estudos-salvos}). Não recebe {@code id} nem {@code usuarioId}, pois o
 * proprietário é sempre determinado exclusivamente a partir do JWT autenticado (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class EstudoIASalvoPostRequestDto {

    @JsonProperty("oferta_disciplina_id")
    @JsonAlias({"ofertaDisciplinaId"})
    private Long ofertaDisciplinaId;

    @JsonProperty("disciplina_nome")
    @JsonAlias({"disciplinaNome"})
    @Size(max = 180, message = "O nome da disciplina deve ter no máximo 180 caracteres.")
    private String disciplinaNome;

    @JsonProperty("tipo")
    @NotBlank(message = "O tipo do estudo salvo é obrigatório (RESUMO ou SIMULADO).")
    @Size(max = 30, message = "O tipo do estudo salvo deve ter no máximo 30 caracteres.")
    private String tipo;

    @JsonProperty("topico_foco")
    @JsonAlias({"topicoFoco"})
    @Size(max = 300, message = "O tópico de foco deve ter no máximo 300 caracteres.")
    private String topicoFoco;

    @JsonProperty("titulo")
    @NotBlank(message = "O título do estudo salvo é obrigatório.")
    @Size(max = 255, message = "O título do estudo salvo deve ter no máximo 255 caracteres.")
    private String titulo;

    @JsonProperty("conteudo_json")
    @JsonAlias({"conteudoJson"})
    @NotBlank(message = "O conteúdo JSON do estudo salvo é obrigatório.")
    @Size(max = 500000, message = "O conteúdo JSON do estudo salvo excede o limite máximo permitido.")
    private String conteudoJson;
}

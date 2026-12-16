package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * DTO de resposta para representação de um resumo ancorado ou simulado interativo salvo
 * pelo usuário autenticado ({@code /ia/estudos-salvos}, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class EstudoIASalvoGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("usuario_id")
    private Long usuarioId;

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("disciplina_nome")
    private String disciplinaNome;

    @JsonProperty("tipo")
    private String tipo;

    @JsonProperty("topico_foco")
    private String topicoFoco;

    @JsonProperty("titulo")
    private String titulo;

    @JsonProperty("conteudo_json")
    private String conteudoJson;

    @JsonProperty("criado_em")
    private OffsetDateTime criadoEm;
}

package br.com.ifba.docente.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO resumido de docente ativo para seleção de orientador de TCC e listagens públicas autenticadas
 * ({@code GET /docentes}), sem exposição de credenciais ou dados pessoais sensíveis (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DocenteResumoResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("usuarioId")
    private Long usuarioId;

    @JsonProperty("nomeCompleto")
    private String nomeCompleto;

    @JsonProperty("titulacao")
    private String titulacao;

    @JsonProperty("areaAtuacao")
    private String areaAtuacao;
}

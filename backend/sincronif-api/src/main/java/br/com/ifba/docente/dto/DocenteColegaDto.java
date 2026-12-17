package br.com.ifba.docente.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Representa um docente colega ativo dos mesmos cursos do docente autenticado
 * ({@code GET /docente/colegas}), para seleção de destinatário na abertura de mediações.
 *
 * @author Equipe SincronIF
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DocenteColegaDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("perfilDocenteId")
    private Long perfilDocenteId;

    @JsonProperty("usuarioId")
    private Long usuarioId;

    @JsonProperty("nomeCompleto")
    private String nomeCompleto;

    @JsonProperty("docenteNome")
    private String docenteNome;

    @JsonProperty("email")
    private String email;

    @JsonProperty("siape")
    private String siape;

    @JsonProperty("titulacao")
    private String titulacao;

    @JsonProperty("areaAtuacao")
    private String areaAtuacao;

    @JsonProperty("cursosSiglas")
    private List<String> cursosSiglas;

    @JsonProperty("disciplinas")
    private List<DocenteColegaDisciplinaDto> disciplinas;
}

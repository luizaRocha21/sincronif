package br.com.ifba.docente.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Representa um conflito estruturado detectado pelo motor de sugestão de datas de prova
 * ou ao cadastrar/atualizar uma avaliação docente, pronto para abertura direta de mediação
 * professor-professor.
 *
 * @author Equipe SincronIF
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ConflitoProvaDetectadoDto {

    @JsonProperty("tipoConflito")
    private String tipoConflito;

    @JsonProperty("severidade")
    private String severidade;

    @JsonProperty("eventoConflitanteId")
    private Long eventoConflitanteId;

    @JsonProperty("tituloEvento")
    private String tituloEvento;

    @JsonProperty("ofertaConflitanteId")
    private Long ofertaConflitanteId;

    @JsonProperty("disciplinaCodigo")
    private String disciplinaCodigo;

    @JsonProperty("disciplinaNome")
    private String disciplinaNome;

    @JsonProperty("docenteConflitoId")
    private Long docenteConflitoId;

    @JsonProperty("docenteConflitoUsuarioId")
    private Long docenteConflitoUsuarioId;

    @JsonProperty("docenteConflitoNome")
    private String docenteConflitoNome;

    @JsonProperty("qtdAlunosEmComum")
    private Integer qtdAlunosEmComum;

    @JsonProperty("faixaHorarioId")
    private Long faixaHorarioId;

    @JsonProperty("faixaHorario")
    private String faixaHorario;

    @JsonProperty("dataConflito")
    private LocalDate dataConflito;

    @JsonProperty("descricao")
    private String descricao;
}

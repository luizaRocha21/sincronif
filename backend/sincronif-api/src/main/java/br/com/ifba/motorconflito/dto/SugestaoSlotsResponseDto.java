package br.com.ifba.motorconflito.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * DTO de resposta consolidada para ranqueamento de melhores datas de prova e opções
 * de reposição de aula ({@code VERDE} / {@code AMARELO}, score 0-100).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SugestaoSlotsResponseDto {

    @JsonProperty("tipo_sugestao")
    private String tipoSugestao;

    @JsonProperty("referencia_id")
    private Long referenciaId;

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("curso_id")
    private Long cursoId;

    @JsonProperty("modalidade_codigo")
    private String modalidadeCodigo;

    @JsonProperty("data_inicio_janela")
    private LocalDate dataInicioJanela;

    @JsonProperty("data_fim_janela")
    private LocalDate dataFimJanela;

    @JsonProperty("total_opcoes_verde")
    private Integer totalOpcoesVerde;

    @JsonProperty("total_opcoes_amarelo")
    private Integer totalOpcoesAmarelo;

    @JsonProperty("opcoes")
    private List<OpcaoSlotRanqueadoDto> opcoes;
}

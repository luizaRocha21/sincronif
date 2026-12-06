package br.com.ifba.motorconflito.dto;

import br.com.ifba.infrastructure.enums.SeveridadeConflitoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO que detalha um conflito operacional, de disponibilidade docente ou violação normativa
 * identificado pelo motor determinístico.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ItemConflitoDetectadoDto {

    @JsonProperty("codigo")
    private String codigo;

    @JsonProperty("categoria")
    private String categoria;

    @JsonProperty("severidade")
    private SeveridadeConflitoEnum severidade;

    @JsonProperty("referencia_id")
    private Long referenciaId;

    @JsonProperty("norma_referencia")
    private String normaReferencia;

    @JsonProperty("qtd_alunos_afetados")
    private Integer qtdAlunosAfetados;

    @JsonProperty("mensagem")
    private String mensagem;
}

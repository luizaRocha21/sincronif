package br.com.ifba.matricula.dto;

import br.com.ifba.infrastructure.enums.OrigemMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * DTO enriquecido com os dados reais da oferta e da disciplina para a listagem de
 * matrículas do estudante autenticado ({@code GET /matriculas/minhas}), evitando
 * rótulos genéricos como "Oferta #1" em Materiais & IA (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MinhaMatriculaResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("ofertaDisciplinaId")
    private Long ofertaDisciplinaId;

    @JsonProperty("disciplinaId")
    private Long disciplinaId;

    @JsonProperty("codigoDisciplina")
    private String codigoDisciplina;

    @JsonProperty("siglaDisciplina")
    private String siglaDisciplina;

    @JsonProperty("nomeDisciplina")
    private String nomeDisciplina;

    @JsonProperty("diarioSuap")
    private String diarioSuap;

    @JsonProperty("codigoOferta")
    private String codigoOferta;

    @JsonProperty("cursoId")
    private Long cursoId;

    @JsonProperty("periodoLetivoId")
    private Long periodoLetivoId;

    @JsonProperty("salaPadrao")
    private String salaPadrao;

    @JsonProperty("status")
    private StatusMatriculaEnum status;

    @JsonProperty("origemMatricula")
    private OrigemMatriculaEnum origemMatricula;

    @JsonProperty("mediaParcial")
    private BigDecimal mediaParcial;

    @JsonProperty("totalFaltas")
    private Integer totalFaltas;

    @JsonProperty("percentualFrequencia")
    private BigDecimal percentualFrequencia;
}

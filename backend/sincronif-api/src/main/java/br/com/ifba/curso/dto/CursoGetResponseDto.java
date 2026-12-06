package br.com.ifba.curso.dto;

import br.com.ifba.infrastructure.enums.TurnoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de curso (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CursoGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("modalidadeId")
    private Long modalidadeId;

    @JsonProperty("codigo")
    private String codigo;

    @JsonProperty("sigla")
    private String sigla;

    @JsonProperty("nome")
    private String nome;

    @JsonProperty("turnoPadrao")
    private TurnoEnum turnoPadrao;

    @JsonProperty("totalPeriodos")
    private Integer totalPeriodos;

    @JsonProperty("cargaHorariaTotal")
    private Integer cargaHorariaTotal;

    @JsonProperty("cargaHorariaEstagio")
    private Integer cargaHorariaEstagio;

    @JsonProperty("cargaHorariaAtividadesComplementares")
    private Integer cargaHorariaAtividadesComplementares;

    @JsonProperty("exigeTcc")
    private Boolean exigeTcc;

    @JsonProperty("corTemaHex")
    private String corTemaHex;

    @JsonProperty("ativo")
    private Boolean ativo;

    @JsonProperty("criadoEm")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizadoEm")
    private OffsetDateTime atualizadoEm;
}

package br.com.ifba.turmabase.dto;

import br.com.ifba.infrastructure.enums.TurnoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de turma base (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class TurmaBaseGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("cursoId")
    private Long cursoId;

    @JsonProperty("periodoLetivoId")
    private Long periodoLetivoId;

    @JsonProperty("codigo")
    private String codigo;

    @JsonProperty("nome")
    private String nome;

    @JsonProperty("semestreReferencia")
    private Integer semestreReferencia;

    @JsonProperty("turno")
    private TurnoEnum turno;

    @JsonProperty("salaPadrao")
    private String salaPadrao;

    @JsonProperty("ativa")
    private Boolean ativa;

    @JsonProperty("criadoEm")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizadoEm")
    private OffsetDateTime atualizadoEm;
}

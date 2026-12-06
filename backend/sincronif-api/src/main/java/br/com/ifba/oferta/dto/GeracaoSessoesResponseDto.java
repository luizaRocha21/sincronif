package br.com.ifba.oferta.dto;

import br.com.ifba.sessaoaula.dto.SessaoAulaGetResponseDto;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO de resposta da geração automática de sessões de aula para uma oferta de disciplina.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class GeracaoSessoesResponseDto {

    @JsonProperty("oferta_id")
    private Long ofertaId;

    @JsonProperty("periodo_letivo_id")
    private Long periodoLetivoId;

    @JsonProperty("total_sessoes_geradas")
    private Integer totalSessoesGeradas;

    @JsonProperty("total_sessoes_ignoradas_existentes")
    private Integer totalSessoesIgnoradasExistentes;

    @JsonProperty("sessoes_geradas")
    private List<SessaoAulaGetResponseDto> sessoesGeradas;
}

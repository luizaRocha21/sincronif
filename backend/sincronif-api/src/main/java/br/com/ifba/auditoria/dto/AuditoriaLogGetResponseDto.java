package br.com.ifba.auditoria.dto;

import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * DTO de resposta somente leitura para consulta da trilha de auditoria (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AuditoriaLogGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("usuarioId")
    private Long usuarioId;

    @JsonProperty("cursoId")
    private Long cursoId;

    @JsonProperty("modalidadeId")
    private Long modalidadeId;

    @JsonProperty("acao")
    private AcaoAuditoriaEnum acao;

    @JsonProperty("entidadeAfetada")
    private String entidadeAfetada;

    @JsonProperty("registroAfetadoId")
    private Long registroAfetadoId;

    @JsonProperty("dadosAnteriores")
    private String dadosAnteriores;

    @JsonProperty("dadosNovos")
    private String dadosNovos;

    @JsonProperty("ipOrigem")
    private String ipOrigem;

    @JsonProperty("dataOcorrencia")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataOcorrencia;

    @JsonProperty("criadoEm")
    private OffsetDateTime criadoEm;
}

package br.com.ifba.periodoletivo.dto;

import br.com.ifba.infrastructure.enums.TipoDiaCalendarioEnum;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição para criação de dia no calendário acadêmico base (sem id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DiaCalendarioBasePostRequestDto {

    @JsonProperty("periodoLetivoId")
    @NotNull(message = "O identificador do período letivo é obrigatório.")
    private Long periodoLetivoId;

    @JsonProperty("modalidadeId")
    @NotNull(message = "O identificador da modalidade de ensino é obrigatório.")
    private Long modalidadeId;

    @JsonProperty("dataReferencia")
    @NotNull(message = "A data de referência é obrigatória.")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataReferencia;

    @JsonProperty("tipoDia")
    @NotNull(message = "O tipo do dia no calendário é obrigatório.")
    private TipoDiaCalendarioEnum tipoDia = TipoDiaCalendarioEnum.LETIVO;

    @JsonProperty("titulo")
    @Size(max = 160, message = "O título deve ter no máximo 160 caracteres.")
    private String titulo;

    @JsonProperty("descricao")
    private String descricao;

    @JsonProperty("ehDiaLetivo")
    private Boolean ehDiaLetivo = Boolean.TRUE;
}

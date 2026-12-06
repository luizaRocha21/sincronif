package br.com.ifba.ia.dto;

import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO editável representando um sábado letivo e o dia da semana de referência
 * correspondente extraído do PDF de calendário acadêmico (RF05).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SabadoReferenciaExtraidoDto {

    @JsonProperty("data_sabado")
    private LocalDate dataSabado;

    @JsonProperty("dia_semana_referencia")
    private DiaSemanaEnum diaSemanaReferencia;

    @JsonProperty("observacao")
    private String observacao;
}

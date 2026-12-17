package br.com.ifba.negociacao.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição para aceitar, recusar ou cancelar uma mediação professor-professor
 * ({@code PATCH /negociacoes-conflito/{id}/responder}).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ResponderMediacaoDocenteRequestDto {

    @JsonProperty("decisao")
    @JsonAlias({"acao", "decision"})
    private String decisao;

    @JsonProperty("mensagem")
    @JsonAlias({"parecer", "parecerConclusao", "parecer_conclusao", "justificativa"})
    @Size(max = 4000, message = "A mensagem de resposta deve ter no máximo 4000 caracteres.")
    private String mensagem;

    @JsonProperty("dataConfirmada")
    @JsonAlias({"data_confirmada", "dataProposta", "novaDataProposta", "nova_data_proposta"})
    private LocalDate dataConfirmada;

    @JsonProperty("faixaHorarioConfirmadaId")
    @JsonAlias({"faixa_horario_confirmada_id", "faixaHorarioPropostaId", "faixa_horario_proposta_id"})
    private Long faixaHorarioConfirmadaId;

    @JsonProperty("minutosExtensaoConfirmado")
    @JsonAlias({"minutos_extensao_confirmado"})
    @Min(value = 0, message = "Os minutos de extensão confirmados devem ser maiores ou iguais a zero.")
    @Max(value = 180, message = "Os minutos de extensão confirmados devem ser no máximo 180.")
    private Integer minutosExtensaoConfirmado;
}

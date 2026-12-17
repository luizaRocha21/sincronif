package br.com.ifba.negociacao.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição para abertura de mediação professor-professor ({@code POST /negociacoes-conflito}).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AbrirMediacaoDocenteRequestDto {

    @JsonProperty("docenteDestinatarioId")
    @JsonAlias({"docente_destinatario_id", "destinatarioDocenteId"})
    private Long docenteDestinatarioId;

    @JsonProperty("destinatarioUsuarioId")
    @JsonAlias({"destinatario_usuario_id", "mediador_usuario_id"})
    private Long destinatarioUsuarioId;

    @JsonProperty("ofertaSolicitanteId")
    @JsonAlias({"oferta_solicitante_id"})
    private Long ofertaSolicitanteId;

    @JsonProperty("eventoOrigemId")
    @JsonAlias({"evento_origem_id", "evento_principal_id", "eventoPrincipalId"})
    private Long eventoOrigemId;

    @JsonProperty("eventoConflitanteId")
    @JsonAlias({"evento_conflitante_id"})
    private Long eventoConflitanteId;

    @JsonProperty("tipoSolicitacao")
    @JsonAlias({"tipo_solicitacao"})
    private String tipoSolicitacao;

    @JsonProperty("dataProposta")
    @JsonAlias({"data_proposta", "nova_data_proposta", "novaDataProposta"})
    private LocalDate dataProposta;

    @JsonProperty("faixaHorarioPropostaId")
    @JsonAlias({"faixa_horario_proposta_id"})
    private Long faixaHorarioPropostaId;

    @JsonProperty("minutosExtensaoProposto")
    @JsonAlias({"minutos_extensao_proposto"})
    @Min(value = 0, message = "Os minutos de extensão propostos devem ser maiores ou iguais a zero.")
    @Max(value = 180, message = "Os minutos de extensão propostos devem ser no máximo 180.")
    private Integer minutosExtensaoProposto;

    @JsonProperty("mensagemInicial")
    @JsonAlias({"mensagem_inicial", "motivo_conflito", "motivoConflito", "mensagem"})
    @NotBlank(message = "A mensagem inicial da mediação é obrigatória.")
    @Size(max = 4000, message = "A mensagem inicial deve ter no máximo 4000 caracteres.")
    private String mensagemInicial;
}

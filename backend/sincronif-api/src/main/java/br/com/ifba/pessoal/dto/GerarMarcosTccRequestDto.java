package br.com.ifba.pessoal.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO opcional de parâmetros para geração dos marcos de TCC na agenda pessoal
 * (Carta de Aceite +15d, Plano +30d, Versão Preliminar -15d da defesa e Entrega Final).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class GerarMarcosTccRequestDto {

    @JsonProperty("data_defesa_prevista")
    private LocalDate dataDefesaPrevista;

    @JsonProperty("data_entrega_final")
    private LocalDate dataEntregaFinal;

    @JsonProperty("titulo_tcc")
    @Size(max = 120, message = "O título do TCC deve ter no máximo 120 caracteres.")
    private String tituloTcc;

    @JsonProperty("orientador_nome")
    @Size(max = 120, message = "O nome do orientador deve ter no máximo 120 caracteres.")
    private String orientadorNome;

    @JsonProperty("sobrescrever_existentes")
    private Boolean sobrescreverExistentes = Boolean.FALSE;
}

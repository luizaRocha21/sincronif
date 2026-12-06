package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição opcional para geração do plano de estudos semanal pela IA
 * ({@code POST /ia/plano-estudos-semanal}), cruzando provas, prazos, transporte
 * e janelas de estudo para gerar blocos editáveis na Camada 4.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PlanoEstudosSemanalRequestDto {

    @JsonProperty("data_inicio_semana")
    private LocalDate dataInicioSemana;

    @JsonProperty("dias_horizonte")
    @Min(value = 1, message = "O horizonte do plano deve ter no mínimo 1 dia.")
    @Max(value = 14, message = "O horizonte do plano deve ter no máximo 14 dias.")
    private Integer diasHorizonte = 7;

    @JsonProperty("horas_meta_semanal")
    @Min(value = 1, message = "A meta semanal de estudo deve ser de no mínimo 1 hora.")
    @Max(value = 70, message = "A meta semanal de estudo deve ser de no máximo 70 horas.")
    private Integer horasMetaSemanal = 12;

    @JsonProperty("janelas_estudo_preferenciais")
    @Size(max = 1500, message = "As janelas de estudo preferenciais devem ter no máximo 1500 caracteres.")
    private String janelasEstudoPreferenciais;

    @JsonProperty("foco_adicional")
    @Size(max = 500, message = "O foco adicional deve ter no máximo 500 caracteres.")
    private String focoAdicional;

    @JsonProperty("substituir_blocos_ia_semana")
    private Boolean substituirBlocosIaSemana = Boolean.TRUE;

    @JsonProperty("salvar_na_camada_4")
    private Boolean salvarNaCamada4 = Boolean.TRUE;
}

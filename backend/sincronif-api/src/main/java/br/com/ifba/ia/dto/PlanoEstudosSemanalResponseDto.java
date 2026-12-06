package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO de resposta do plano de estudos semanal gerado pela IA ({@code POST /ia/plano-estudos-semanal}),
 * com blocos editáveis persistidos ou prontos para edição na Camada 4.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PlanoEstudosSemanalResponseDto {

    @JsonProperty("usuario_id")
    private Long usuarioId;

    @JsonProperty("data_inicio_semana")
    private LocalDate dataInicioSemana;

    @JsonProperty("data_fim_semana")
    private LocalDate dataFimSemana;

    @JsonProperty("salvo_na_camada_4")
    private Boolean salvoNaCamada4;

    @JsonProperty("total_blocos_gerados")
    private Integer totalBlocosGerados;

    @JsonProperty("total_horas_planejadas")
    private BigDecimal totalHorasPlanejadas;

    @JsonProperty("provas_e_prazos_considerados")
    private Integer provasEPrazosConsiderados;

    @JsonProperty("resumo_estrategia")
    private String resumoEstrategia;

    @JsonProperty("alertas_logistica")
    private List<String> alertasLogistica = new ArrayList<>();

    @JsonProperty("blocos")
    private List<BlocoEstudoSemanalDto> blocos = new ArrayList<>();
}

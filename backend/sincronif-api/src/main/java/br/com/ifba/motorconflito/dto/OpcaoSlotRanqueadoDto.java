package br.com.ifba.motorconflito.dto;

import br.com.ifba.infrastructure.enums.ClassificacaoSlotEnum;
import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * DTO que representa um slot candidato (data + faixa horária) ranqueado determinísticamente
 * de 0 a 100 com classificação {@code VERDE} ou {@code AMARELO}, incluindo dias regulares,
 * dias fora do horário regular e Sábados de Referência.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class OpcaoSlotRanqueadoDto {

    @JsonProperty("data")
    private LocalDate data;

    @JsonProperty("dia_semana")
    private DiaSemanaEnum diaSemana;

    @JsonProperty("faixa_horario_id")
    private Long faixaHorarioId;

    @JsonProperty("faixa_horario_codigo")
    private String faixaHorarioCodigo;

    @JsonProperty("hora_inicio")
    private LocalTime horaInicio;

    @JsonProperty("hora_fim")
    private LocalTime horaFim;

    @JsonProperty("score")
    private Integer score;

    @JsonProperty("classificacao")
    private ClassificacaoSlotEnum classificacao;

    @JsonProperty("origem_slot")
    private String origemSlot;

    @JsonProperty("eh_sabado_referencia")
    private Boolean ehSabadoReferencia;

    @JsonProperty("dia_semana_referencia_sabado")
    private DiaSemanaEnum diaSemanaReferenciaSabado;

    @JsonProperty("qtd_alunos_conflito_horario")
    private Integer qtdAlunosConflitoHorario;

    @JsonProperty("qtd_provas_no_mesmo_dia")
    private Integer qtdProvasNoMesmoDia;

    @JsonProperty("excede_limite_horas_dia")
    private Boolean excedeLimiteHorasDia;

    @JsonProperty("motivos")
    private List<String> motivos;

    @JsonProperty("qtd_alunos_livres")
    private Integer qtdAlunosLivres;

    @JsonProperty("qtd_alunos_com_conflito")
    private Integer qtdAlunosComConflito;

    @JsonProperty("disciplinas_conflitantes")
    private List<String> disciplinasConflitantes;

    @JsonProperty("qtd_intermunicipais_deslocamento_extra")
    private Integer qtdIntermunicipaisDeslocamentoExtra;

    @JsonProperty("qtd_intermunicipais_ja_no_campus")
    private Integer qtdIntermunicipaisJaNoCampus;

    @JsonProperty("menor_horario_saida")
    private LocalTime menorHorarioSaida;

    public OpcaoSlotRanqueadoDto(
            LocalDate data,
            DiaSemanaEnum diaSemana,
            Long faixaHorarioId,
            String faixaHorarioCodigo,
            LocalTime horaInicio,
            LocalTime horaFim,
            Integer score,
            ClassificacaoSlotEnum classificacao,
            String origemSlot,
            Boolean ehSabadoReferencia,
            DiaSemanaEnum diaSemanaReferenciaSabado,
            Integer qtdAlunosConflitoHorario,
            Integer qtdProvasNoMesmoDia,
            Boolean excedeLimiteHorasDia,
            List<String> motivos) {
        this(
                data,
                diaSemana,
                faixaHorarioId,
                faixaHorarioCodigo,
                horaInicio,
                horaFim,
                score,
                classificacao,
                origemSlot,
                ehSabadoReferencia,
                diaSemanaReferenciaSabado,
                qtdAlunosConflitoHorario,
                qtdProvasNoMesmoDia,
                excedeLimiteHorasDia,
                motivos,
                null,
                qtdAlunosConflitoHorario,
                List.of(),
                0,
                0,
                null
        );
    }

    @JsonProperty("qtdAlunosLivres")
    public Integer getQtdAlunosLivresCamel() {
        return this.qtdAlunosLivres;
    }

    @JsonProperty("qtdAlunosComConflito")
    public Integer getQtdAlunosComConflitoCamel() {
        return this.qtdAlunosComConflito;
    }

    @JsonProperty("disciplinasConflitantes")
    public List<String> getDisciplinasConflitantesCamel() {
        return this.disciplinasConflitantes;
    }

    @JsonProperty("qtdIntermunicipaisDeslocamentoExtra")
    public Integer getQtdIntermunicipaisDeslocamentoExtraCamel() {
        return this.qtdIntermunicipaisDeslocamentoExtra;
    }

    @JsonProperty("qtdIntermunicipaisJaNoCampus")
    public Integer getQtdIntermunicipaisJaNoCampusCamel() {
        return this.qtdIntermunicipaisJaNoCampus;
    }

    @JsonProperty("menorHorarioSaida")
    public LocalTime getMenorHorarioSaidaCamel() {
        return this.menorHorarioSaida;
    }
}

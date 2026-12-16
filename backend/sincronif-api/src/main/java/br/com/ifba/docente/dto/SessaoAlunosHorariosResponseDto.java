package br.com.ifba.docente.dto;

import br.com.ifba.infrastructure.enums.NivelAlertaDeslocamentoEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * DTO de resposta com métricas agregadas em tempo real e lista de alunos/horários
 * de deslocamento vinculados a uma sessão de aula do docente.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SessaoAlunosHorariosResponseDto {

    @JsonProperty("sessaoAulaId")
    private Long sessaoAulaId;

    @JsonProperty("ofertaDisciplinaId")
    private Long ofertaDisciplinaId;

    @JsonProperty("disciplinaCodigo")
    private String disciplinaCodigo;

    @JsonProperty("disciplinaNome")
    private String disciplinaNome;

    @JsonProperty("dataAula")
    private LocalDate dataAula;

    @JsonProperty("status")
    private StatusSessaoAulaEnum status;

    @JsonProperty("qtdAlunosTotal")
    private Integer qtdAlunosTotal;

    @JsonProperty("qtdAlunosDeslocamento")
    private Integer qtdAlunosDeslocamento;

    @JsonProperty("menorHorarioSaida")
    private LocalTime menorHorarioSaida;

    @JsonProperty("qtdAlunosAulaUnica")
    private Integer qtdAlunosAulaUnica;

    @JsonProperty("menorSaidaAulaUnica")
    private LocalTime menorSaidaAulaUnica;

    @JsonProperty("nivelAlerta")
    private NivelAlertaDeslocamentoEnum nivelAlerta;

    @JsonProperty("alunos")
    private List<AlunoHorarioDeslocamentoDto> alunos;
}

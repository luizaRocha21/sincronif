package br.com.ifba.evento.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO de resposta para {@code POST /eventos-academicos/{id}/estender-prova},
 * contendo o evento atualizado e o resumo das notificações Web Push disparadas
 * aos docentes do horário seguinte com alunos em comum.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class EstenderProvaResponseDto {

    @JsonProperty("evento")
    private EventoAcademicoGetResponseDto evento;

    @JsonProperty("minutos_adicionados")
    private Integer minutosAdicionados;

    @JsonProperty("minutos_extensao_total")
    private Integer minutosExtensaoTotal;

    @JsonProperty("faixa_horario_seguinte_codigo")
    private String faixaHorarioSeguinteCodigo;

    @JsonProperty("total_docentes_notificados")
    private Integer totalDocentesNotificados;

    @JsonProperty("total_notificacoes_push_enviadas")
    private Integer totalNotificacoesPushEnviadas;

    @JsonProperty("docentes_notificados")
    private List<DocenteNotificadoExtensaoDto> docentesNotificados;
}

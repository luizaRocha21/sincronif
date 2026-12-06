package br.com.ifba.evento.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO resumido (LGPD) representando um docente do horário seguinte com alunos em comum
 * notificado sobre a extensão de uma prova presencial.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DocenteNotificadoExtensaoDto {

    @JsonProperty("perfil_docente_id")
    private Long perfilDocenteId;

    @JsonProperty("usuario_docente_id")
    private Long usuarioDocenteId;

    @JsonProperty("sessao_aula_seguinte_id")
    private Long sessaoAulaSeguinteId;

    @JsonProperty("oferta_disciplina_seguinte_id")
    private Long ofertaDisciplinaSeguinteId;

    @JsonProperty("faixa_horario_seguinte_codigo")
    private String faixaHorarioSeguinteCodigo;

    @JsonProperty("qtd_alunos_em_comum")
    private Integer qtdAlunosEmComum;

    @JsonProperty("notificacao_push_enviada")
    private Boolean notificacaoPushEnviada;
}

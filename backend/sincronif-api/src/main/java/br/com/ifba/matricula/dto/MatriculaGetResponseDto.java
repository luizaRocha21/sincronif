package br.com.ifba.matricula.dto;

import br.com.ifba.infrastructure.enums.OrigemMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de Matricula.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MatriculaGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("perfil_estudante_id")
    private Long perfilEstudanteId;

    @JsonProperty("origem_matricula")
    private OrigemMatriculaEnum origemMatricula;

    @JsonProperty("status")
    private StatusMatriculaEnum status;

    @JsonProperty("diario_suap_local")
    private String diarioSuapLocal;

    @JsonProperty("disciplina_nome_local")
    private String disciplinaNomeLocal;

    @JsonProperty("horarios_locais_json")
    private String horariosLocaisJson;

    @JsonProperty("mesclavel")
    private Boolean mesclavel;

    @JsonProperty("media_parcial")
    private BigDecimal mediaParcial;

    @JsonProperty("total_faltas")
    private Integer totalFaltas;

    @JsonProperty("percentual_frequencia")
    private BigDecimal percentualFrequencia;

    @JsonProperty("notificacao_push_ativa")
    private Boolean notificacaoPushAtiva;

    @JsonProperty("data_matricula")
    private OffsetDateTime dataMatricula;

    @JsonProperty("atualizado_em")
    private OffsetDateTime atualizadoEm;

    @JsonProperty("codigoDisciplina")
    private String codigoDisciplina;

    @JsonProperty("nomeDisciplina")
    private String nomeDisciplina;

    @JsonProperty("diarioSuap")
    private String diarioSuap;

    @JsonProperty("ofertaDisciplinaId")
    public Long getOfertaDisciplinaIdCamel() {
        return this.ofertaDisciplinaId;
    }
}

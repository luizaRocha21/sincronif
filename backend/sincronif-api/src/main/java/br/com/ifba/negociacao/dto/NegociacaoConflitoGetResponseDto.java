package br.com.ifba.negociacao.dto;

import br.com.ifba.infrastructure.enums.StatusNegociacaoConflitoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de NegociacaoConflito.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class NegociacaoConflitoGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("curso_id")
    private Long cursoId;

    @JsonProperty("turma_base_id")
    private Long turmaBaseId;

    @JsonProperty("evento_principal_id")
    private Long eventoPrincipalId;

    @JsonProperty("evento_conflitante_id")
    private Long eventoConflitanteId;

    @JsonProperty("iniciada_por_usuario_id")
    private Long iniciadaPorUsuarioId;

    @JsonProperty("mediador_usuario_id")
    private Long mediadorUsuarioId;

    @JsonProperty("data_conflito")
    private LocalDate dataConflito;

    @JsonProperty("nova_data_proposta")
    private LocalDate novaDataProposta;

    @JsonProperty("motivo_conflito")
    private String motivoConflito;

    @JsonProperty("status")
    private StatusNegociacaoConflitoEnum status;

    @JsonProperty("resolvida_em")
    private OffsetDateTime resolvidaEm;

    @JsonProperty("criado_em")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizado_em")
    private OffsetDateTime atualizadoEm;
}

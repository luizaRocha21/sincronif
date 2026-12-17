package br.com.ifba.negociacao.dto;

import br.com.ifba.infrastructure.enums.StatusNegociacaoConflitoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * DTO de resposta para consultas de NegociacaoConflito, preservando todos os campos
 * originais em snake_case e incluindo metadados enriquecidos da mediação professor-professor.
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

    // ==================== Campos enriquecidos de mediação professor-professor ====================

    @JsonProperty("docenteSolicitanteId")
    private Long docenteSolicitanteId;

    @JsonProperty("solicitanteNome")
    private String solicitanteNome;

    @JsonProperty("docenteDestinatarioId")
    private Long docenteDestinatarioId;

    @JsonProperty("destinatarioNome")
    private String destinatarioNome;

    @JsonProperty("ehSolicitante")
    private Boolean ehSolicitante;

    @JsonProperty("ehDestinatario")
    private Boolean ehDestinatario;

    @JsonProperty("podeResponder")
    private Boolean podeResponder;

    @JsonProperty("tipoSolicitacao")
    private String tipoSolicitacao;

    @JsonProperty("eventoPrincipalTitulo")
    private String eventoPrincipalTitulo;

    @JsonProperty("eventoConflitanteTitulo")
    private String eventoConflitanteTitulo;

    @JsonProperty("ofertaSolicitanteId")
    private Long ofertaSolicitanteId;

    @JsonProperty("disciplinaOrigemCodigo")
    private String disciplinaOrigemCodigo;

    @JsonProperty("disciplinaOrigemNome")
    private String disciplinaOrigemNome;

    @JsonProperty("disciplinaConflitoCodigo")
    private String disciplinaConflitoCodigo;

    @JsonProperty("disciplinaConflitoNome")
    private String disciplinaConflitoNome;

    @JsonProperty("qtdAlunosEmComum")
    private Integer qtdAlunosEmComum;

    @JsonProperty("dataProposta")
    private LocalDate dataProposta;

    @JsonProperty("faixaHorarioPropostaId")
    private Long faixaHorarioPropostaId;

    @JsonProperty("faixaHorarioPropostaCodigo")
    private String faixaHorarioPropostaCodigo;

    @JsonProperty("minutosExtensaoProposto")
    private Integer minutosExtensaoProposto;

    @JsonProperty("mensagens")
    private List<MensagemNegociacaoGetResponseDto> mensagens;
}

package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO de resposta estruturada em JSON do guia de revisão gerado via RAG pgvector + ementa
 * ({@code POST /ia/guia-revisao/{ofertaId}}), contendo resumo, estilo docente, dicas e simulado.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class GuiaRevisaoResponseDto {

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("disciplina_codigo")
    private String disciplinaCodigo;

    @JsonProperty("disciplina_nome")
    private String disciplinaNome;

    @JsonProperty("docente_nome")
    private String docenteNome;

    @JsonProperty("topico_foco")
    private String topicoFoco;

    @JsonProperty("consulta_semantica_utilizada")
    private String consultaSemanticaUtilizada;

    @JsonProperty("total_materiais_rag_utilizados")
    private Integer totalMateriaisRagUtilizados;

    @JsonProperty("materiais_referenciados")
    private List<MaterialReferenciadoGuiaDto> materiaisReferenciados = new ArrayList<>();

    @JsonProperty("resumo_geral")
    private String resumoGeral;

    @JsonProperty("topicos_chave")
    private List<TopicoRevisaoDto> topicosChave = new ArrayList<>();

    @JsonProperty("estilo_docente")
    private EstiloDocenteGuiaDto estiloDocente;

    @JsonProperty("dicas_estudo")
    private List<String> dicasEstudo = new ArrayList<>();

    @JsonProperty("simulado")
    private List<QuestaoSimuladoDto> simulado = new ArrayList<>();

    @JsonProperty("avisos")
    private List<String> avisos = new ArrayList<>();
}

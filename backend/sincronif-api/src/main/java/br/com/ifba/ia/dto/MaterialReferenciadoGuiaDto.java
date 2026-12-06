package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de metadados de cada material do Google Classroom recuperado via RAG pgvector
 * utilizado como base para o guia de revisão.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MaterialReferenciadoGuiaDto {

    @JsonProperty("material_id")
    private Long materialId;

    @JsonProperty("titulo")
    private String titulo;

    @JsonProperty("tipo_material")
    private String tipoMaterial;

    @JsonProperty("distancia_vetorial")
    private Double distanciaVetorial;
}

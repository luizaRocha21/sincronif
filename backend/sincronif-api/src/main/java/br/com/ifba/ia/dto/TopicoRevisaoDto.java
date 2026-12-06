package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO de tópico-chave estruturado no resumo do guia de revisão.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class TopicoRevisaoDto {

    @JsonProperty("titulo")
    private String titulo;

    @JsonProperty("sintese")
    private String sintese;

    @JsonProperty("pontos_criticos")
    private List<String> pontosCriticos = new ArrayList<>();

    @JsonProperty("referencia_material")
    private String referenciaMaterial;
}

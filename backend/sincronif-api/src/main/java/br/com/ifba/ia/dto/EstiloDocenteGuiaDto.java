package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO que descreve o estilo avaliativo e didático do docente inferido a partir dos
 * materiais da oferta, avaliações registradas e ementa.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class EstiloDocenteGuiaDto {

    @JsonProperty("perfil_avaliativo")
    private String perfilAvaliativo;

    @JsonProperty("enfase_teoria_vs_pratica")
    private String enfaseTeoriaVsPratica;

    @JsonProperty("padroes_cobranca")
    private List<String> padroesCobranca = new ArrayList<>();

    @JsonProperty("evidencias_observadas")
    private List<String> evidenciasObservadas = new ArrayList<>();
}

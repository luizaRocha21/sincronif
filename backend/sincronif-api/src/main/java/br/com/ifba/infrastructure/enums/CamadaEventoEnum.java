package br.com.ifba.infrastructure.enums;

/**
 * Camadas hierárquicas de visibilidade e escrita dos eventos acadêmicos no SincronIF:
 * Camada 1 ({@code GERAL_CAMPUS}), Camada 2B ({@code GERAL_CURSO}) e Camada 3 ({@code DISCIPLINA}).
 *
 * @author Equipe SincronIF
 */
public enum CamadaEventoEnum {
    GERAL_CAMPUS,
    GERAL_CURSO,
    DISCIPLINA
}

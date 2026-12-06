package br.com.ifba.motorconflito.strategy;

import br.com.ifba.infrastructure.enums.SeveridadeConflitoEnum;

/**
 * Representa uma violação ou alerta normativo determinístico produzido por uma
 * estratégia de modalidade de ensino (ex.: Resolução CONSUP/IFBA nº 23/2019).
 *
 * @author Equipe SincronIF
 */
public record RegraModalidadeViolacao(
        String codigoRegra,
        SeveridadeConflitoEnum severidade,
        String normaReferencia,
        String mensagem,
        int qtdEstudantesAfetados
) {
}

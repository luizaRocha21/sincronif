package br.com.ifba.motorconflito.strategy;

import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.modalidade.entity.ModalidadeEnsino;
import br.com.ifba.modalidade.repository.ModalidadeEnsinoRepository;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Fábrica responsável por resolver a estratégia normativa ativa ({@link IRegraModalidadeStrategy})
 * a partir do identificador ou código da modalidade de ensino cadastrada no campus:
 * <ul>
 *     <li>{@code SUPERIOR} -> {@link RegraSuperiorStrategy} (Res. CONSUP/IFBA nº 23/2019).</li>
 *     <li>{@code TECNICO_INTEGRADO} (alias {@code INTEGRADO}) -> {@link RegraIntegradoStrategy} (anual, 200 dias, 3 unidades, TurmaBase).</li>
 *     <li>{@code PROEJA} -> {@link RegraProejaStrategy} (semestral, 100 dias).</li>
 * </ul>
 *
 * @author Equipe SincronIF
 */
@Component
@Log4j2
public class RegraModalidadeFactory {

    private static final Map<String, String> ALIASES_CODIGO = Map.of(
            "INTEGRADO", RegraIntegradoStrategy.CODIGO_MODALIDADE_INTEGRADO,
            "MEDIO_INTEGRADO", RegraIntegradoStrategy.CODIGO_MODALIDADE_INTEGRADO
    );

    private final Map<String, IRegraModalidadeStrategy> estrategiasPorCodigo;
    private final ModalidadeEnsinoRepository modalidadeEnsinoRepository;

    public RegraModalidadeFactory(
            List<IRegraModalidadeStrategy> estrategias,
            ModalidadeEnsinoRepository modalidadeEnsinoRepository) {
        Map<String, IRegraModalidadeStrategy> mapa = new LinkedHashMap<>();
        if (estrategias != null) {
            for (IRegraModalidadeStrategy strategy : estrategias) {
                mapa.put(normalizarCodigo(strategy.getCodigoModalidade()), strategy);
            }
        }
        this.estrategiasPorCodigo = Collections.unmodifiableMap(mapa);
        this.modalidadeEnsinoRepository = modalidadeEnsinoRepository;
        log.info("RegraModalidadeFactory inicializada com {} estratégia(s): {}",
                this.estrategiasPorCodigo.size(), this.estrategiasPorCodigo.keySet());
    }

    /**
     * Resolve a estratégia normativa ativa para uma modalidade pelo seu identificador no banco.
     *
     * @param modalidadeId Identificador único da {@link ModalidadeEnsino}.
     * @return Estratégia normativa ativa correspondente.
     */
    public IRegraModalidadeStrategy obterPorModalidadeId(Long modalidadeId) {
        if (modalidadeId == null) {
            throw new BusinessException("O identificador da modalidade de ensino é obrigatório.");
        }
        ModalidadeEnsino modalidade = modalidadeEnsinoRepository.findById(modalidadeId)
                .orElseThrow(() -> new BusinessException(
                        "Modalidade de ensino não encontrada para o id: " + modalidadeId));

        if (!Boolean.TRUE.equals(modalidade.getAtiva())) {
            throw new BusinessException(
                    "A modalidade de ensino '" + modalidade.getCodigo()
                            + "' está inativa e não possui motor normativo habilitado.");
        }
        return obterPorCodigo(modalidade.getCodigo());
    }

    /**
     * Resolve a estratégia normativa ativa pelo código da modalidade
     * ({@code SUPERIOR}, {@code TECNICO_INTEGRADO}/{@code INTEGRADO} ou {@code PROEJA}).
     *
     * @param codigoModalidade Código institucional da modalidade.
     * @return Estratégia normativa ativa.
     */
    public IRegraModalidadeStrategy obterPorCodigo(String codigoModalidade) {
        if (codigoModalidade == null || codigoModalidade.isBlank()) {
            throw new BusinessException("O código da modalidade de ensino é obrigatório.");
        }
        String chaveNormalizada = normalizarCodigo(codigoModalidade);
        String chaveCanonica = ALIASES_CODIGO.getOrDefault(chaveNormalizada, chaveNormalizada);
        IRegraModalidadeStrategy strategy = estrategiasPorCodigo.get(chaveCanonica);
        if (strategy == null || !strategy.isAtiva()) {
            throw new BusinessException(
                    "Não existe estratégia normativa ativa implementada para a modalidade: " + chaveCanonica);
        }
        return strategy;
    }

    /**
     * Retorna o conjunto imutável de códigos de modalidade registrados na fábrica.
     *
     * @return Códigos registrados (ex.: {@code SUPERIOR}, {@code TECNICO_INTEGRADO}, {@code PROEJA}).
     */
    public Set<String> listarCodigosRegistrados() {
        return estrategiasPorCodigo.keySet();
    }

    private String normalizarCodigo(String codigo) {
        return codigo.trim().toUpperCase(Locale.ROOT);
    }
}

package br.com.ifba.infrastructure.mapper;

import org.modelmapper.ModelMapper;
import org.modelmapper.config.Configuration;
import org.modelmapper.convention.MatchingStrategies;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Utilitário de mapeamento objeto-objeto utilizando ModelMapper 3.0.0 (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Component
public class ObjectMapperUtil {

    private static final ModelMapper MODEL_MAPPER;

    static {
        MODEL_MAPPER = new ModelMapper();
        MODEL_MAPPER.getConfiguration()
                .setAmbiguityIgnored(true)
                .setMatchingStrategy(MatchingStrategies.STRICT)
                .setFieldMatchingEnabled(true)
                .setFieldAccessLevel(Configuration.AccessLevel.PRIVATE);
    }

    /**
     * Converte um objeto de entrada para uma nova instância da classe de destino.
     *
     * @param input Objeto de origem.
     * @param clazz Classe de destino.
     * @param <Input> Tipo do objeto de origem.
     * @param <Output> Tipo do objeto de destino.
     * @return Instância mapeada do tipo Output.
     */
    public <Input, Output> Output map(final Input input, final Class<Output> clazz) {
        if (input == null) {
            return null;
        }
        return MODEL_MAPPER.map(input, clazz);
    }

    /**
     * Converte uma coleção de objetos para uma lista de instâncias da classe de destino.
     *
     * @param objectList Coleção de objetos de origem.
     * @param outClass Classe de destino.
     * @param <Input> Tipo dos elementos de origem.
     * @param <Output> Tipo dos elementos de destino.
     * @return Lista de objetos mapeados.
     */
    public <Input, Output> List<Output> mapAll(final Collection<Input> objectList, final Class<Output> outClass) {
        return objectList.stream()
                .map(entity -> this.map(entity, outClass))
                .collect(Collectors.toList());
    }
}

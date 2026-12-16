package br.com.ifba.infrastructure.mapper;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;

import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Desserializador tolerante para {@link LocalTime} que converte strings vazias ou em branco
 * para {@code null} e aceita os formatos {@code HH:mm}, {@code H:mm} e {@code HH:mm:ss}
 * sem gerar erro de JSON malformado (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public class LenientLocalTimeDeserializer extends JsonDeserializer<LocalTime> {

    private static final DateTimeFormatter FORMATO_HORA_FLEXIVEL =
            DateTimeFormatter.ofPattern("H:mm[:ss]");

    @Override
    public LocalTime deserialize(final JsonParser parser, final DeserializationContext context)
            throws IOException {
        if (parser.currentToken() == JsonToken.VALUE_NULL) {
            return null;
        }
        final String bruto = parser.getValueAsString();
        if (bruto == null || bruto.isBlank()) {
            return null;
        }
        final String texto = bruto.trim();
        try {
            return LocalTime.parse(texto, FORMATO_HORA_FLEXIVEL);
        } catch (final DateTimeParseException ex) {
            return LocalTime.parse(texto, DateTimeFormatter.ISO_LOCAL_TIME);
        }
    }
}

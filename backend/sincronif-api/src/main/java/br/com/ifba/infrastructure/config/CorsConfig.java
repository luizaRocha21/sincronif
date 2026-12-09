package br.com.ifba.infrastructure.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;

/**
 * Configuração global de CORS da API SincronIF lendo a propriedade app.cors.allowed-origins.
 *
 * @author Equipe SincronIF
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Value("${app.cors.allowed-origins:https://sincronif.vercel.app,http://localhost:3000,http://localhost:5173}")
    private String allowedOrigins;

    @PostConstruct
    public void validarConfiguracaoInicial() {
        resolverEValidarOrigens();
    }

    @Override
    public void addCorsMappings(final CorsRegistry registry) {
        final String[] origins = resolverEValidarOrigens();
        registry.addMapping("/**")
                .allowedOrigins(origins)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("Authorization", "Content-Type", "Accept", "X-Google-Access-Token")
                .allowCredentials(true)
                .maxAge(3600);
    }

    private String[] resolverEValidarOrigens() {
        final String bruto = allowedOrigins == null ? "" : allowedOrigins;
        final String[] origins = Arrays.stream(bruto.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toArray(String[]::new);

        for (final String origin : origins) {
            if ("*".equals(origin)) {
                throw new IllegalStateException(
                        "Configuração CORS inválida: origem '*' não é permitida com allowCredentials(true).");
            }
        }
        return origins;
    }
}

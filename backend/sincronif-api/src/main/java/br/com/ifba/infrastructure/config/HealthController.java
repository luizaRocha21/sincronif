package br.com.ifba.infrastructure.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Controller de verificação de disponibilidade (healthcheck) da API SincronIF.
 *
 * @author Equipe SincronIF
 */
@RestController
public class HealthController {

    /**
     * Retorna o status operacional básico da API para healthchecks da raiz e de /health.
     *
     * @apiNote Endpoint GET "/" e GET "/health" utilizado por monitoramento e probes de deploy.
     * @return ResponseEntity 200 OK com status operacional e identificação do serviço.
     */
    @GetMapping(path = {"/", "/health"}, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, String>> health() {
        final Map<String, String> body = new LinkedHashMap<>();
        body.put("status", "UP");
        body.put("service", "sincronif-api");

        return ResponseEntity.status(HttpStatus.OK).body(body);
    }
}

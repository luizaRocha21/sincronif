package br.com.ifba;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Classe principal de inicialização da API SincronIF (IFBA Campus Irecê).
 *
 * @author Equipe SincronIF
 */
@SpringBootApplication
@EnableScheduling
public class SincronIfApplication {

    public static void main(String[] args) {
        SpringApplication.run(SincronIfApplication.class, args);
    }
}

package br.com.ifba.infrastructure.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.regex.Pattern;

/**
 * Serviço utilitário para geração e verificação de hashes BCrypt de credenciais de acesso.
 *
 * @author Equipe SincronIF
 */
@Service
public class PasswordHashService {

    private static final int BCRYPT_STRENGTH = 12;
    private static final Pattern BCRYPT_PATTERN =
            Pattern.compile("^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$");

    private final BCryptPasswordEncoder passwordEncoder;

    public PasswordHashService() {
        this.passwordEncoder = new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }

    /**
     * Gera o hash BCrypt de uma senha em texto plano.
     *
     * @param senhaPlana Credencial em texto plano.
     * @return Hash BCrypt seguro.
     */
    public String gerarHash(String senhaPlana) {
        return passwordEncoder.encode(senhaPlana);
    }

    /**
     * Verifica se a senha informada corresponde ao hash BCrypt armazenado.
     *
     * @param senhaPlana Credencial fornecida no login.
     * @param hashArmazenado Hash BCrypt persistido no banco.
     * @return {@code true} quando a credencial coincide.
     */
    public boolean verificarSenha(String senhaPlana, String hashArmazenado) {
        if (senhaPlana == null || hashArmazenado == null || hashArmazenado.isBlank()) {
            return false;
        }
        return passwordEncoder.matches(senhaPlana, hashArmazenado);
    }

    /**
     * Verifica se o valor informado já está no formato de hash BCrypt.
     *
     * @param valor String a inspecionar.
     * @return {@code true} se já for um hash BCrypt válido.
     */
    public boolean ehHashBcrypt(String valor) {
        return valor != null && BCRYPT_PATTERN.matcher(valor).matches();
    }
}

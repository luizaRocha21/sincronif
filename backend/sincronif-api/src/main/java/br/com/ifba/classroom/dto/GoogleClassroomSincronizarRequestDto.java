package br.com.ifba.classroom.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de entrada para o endpoint {@code POST /classroom/sincronizar} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class GoogleClassroomSincronizarRequestDto {

    @JsonProperty("accessToken")
    @JsonAlias("access_token")
    @Size(max = 4096, message = "A credencial informada é inválida. Conecte sua conta novamente.")
    private String accessToken;
}

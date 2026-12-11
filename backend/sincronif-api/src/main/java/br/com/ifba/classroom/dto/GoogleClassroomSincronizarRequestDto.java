package br.com.ifba.classroom.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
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
    @NotBlank(message = "Conecte sua conta do Google Classroom antes de sincronizar.")
    @Size(max = 4096, message = "A credencial informada é inválida. Conecte sua conta novamente.")
    private String accessToken;
}

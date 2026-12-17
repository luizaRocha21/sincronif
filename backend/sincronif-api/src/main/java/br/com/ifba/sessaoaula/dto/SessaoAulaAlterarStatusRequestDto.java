package br.com.ifba.sessaoaula.dto;

import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para alteração de status de uma SessaoAula
 * (PUT /sessoes-aula/alterar-status: PENDENTE, CONFIRMADA, NEGADA, ASSINCRONA + comentarioDocente).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SessaoAulaAlterarStatusRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador da sessão de aula é obrigatório.")
    private Long id;

    @JsonProperty("status")
    @NotNull(message = "O novo status da sessão de aula é obrigatório.")
    private StatusSessaoAulaEnum status;

    @JsonProperty("comentario_docente")
    @JsonAlias({"comentarioDocente", "justificativa"})
    @Size(max = 1000, message = "O comentário docente deve ter no máximo 1000 caracteres.")
    private String comentarioDocente;
}

package br.com.ifba.reposicao.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para o endpoint {@code POST /acordos-liberacao/{id}/aceitar},
 * permitindo complementar metadados da {@code SessaoAula} gerada do tipo {@code REPOSICAO}.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AceitarAcordoLiberacaoRequestDto {

    @JsonProperty("sala_utilizada")
    @Size(max = 80, message = "A sala utilizada deve ter no máximo 80 caracteres.")
    private String salaUtilizada;

    @JsonProperty("conteudo_programatico")
    @Size(max = 255, message = "O conteúdo programático deve ter no máximo 255 caracteres.")
    private String conteudoProgramatico;

    @JsonProperty("observacao_estudantes")
    @Size(max = 1000, message = "A observação aos estudantes deve ter no máximo 1000 caracteres.")
    private String observacaoEstudantes;

    @JsonProperty("parecer_final")
    @Size(max = 2000, message = "O parecer final deve ter no máximo 2000 caracteres.")
    private String parecerFinal;
}

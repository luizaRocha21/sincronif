package br.com.ifba.estudante.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

/**
 * DTO de requisição para criação de perfil estudantil (sem id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PerfilEstudantePostRequestDto {

    @JsonProperty("usuarioId")
    @NotNull(message = "O identificador do usuário é obrigatório.")
    private Long usuarioId;

    @JsonProperty("cursoId")
    @NotNull(message = "O identificador do curso é obrigatório.")
    private Long cursoId;

    @JsonProperty("turmaBaseId")
    private Long turmaBaseId;

    @JsonProperty("matriculaSuap")
    @NotBlank(message = "A matrícula SUAP é obrigatória.")
    @Size(min = 4, max = 40, message = "A matrícula SUAP deve ter entre 4 e 40 caracteres.")
    private String matriculaSuap;

    @JsonProperty("semestreIngresso")
    @NotBlank(message = "O semestre de ingresso é obrigatório.")
    @Size(min = 4, max = 15, message = "O semestre de ingresso deve ter entre 4 e 15 caracteres.")
    private String semestreIngresso;

    @JsonProperty("semestreAtual")
    @Min(value = 1, message = "O semestre atual deve ser no mínimo 1.")
    private Integer semestreAtual = 1;

    @JsonProperty("cidadeResidencia")
    @NotBlank(message = "A cidade de residência é obrigatória.")
    @Size(min = 2, max = 100, message = "A cidade de residência deve ter entre 2 e 100 caracteres.")
    private String cidadeResidencia = "Irecê";

    @JsonProperty("utilizaTransporteIntermunicipal")
    private Boolean utilizaTransporteIntermunicipal = Boolean.FALSE;

    @JsonProperty("tempoMedioDeslocamentoMin")
    @Min(value = 0, message = "O tempo médio de deslocamento não pode ser negativo.")
    private Integer tempoMedioDeslocamentoMin = 15;

    @JsonProperty("horarioSaidaCasa")
    @JsonFormat(pattern = "HH:mm[:ss]")
    private LocalTime horarioSaidaCasa;

    @JsonProperty("meioTransporte")
    @Size(max = 60, message = "O meio de transporte deve ter no máximo 60 caracteres.")
    private String meioTransporte;

    @JsonProperty("acompanhamentoNapne")
    private Boolean acompanhamentoNapne = Boolean.FALSE;

    @JsonProperty("janelasEstudoJson")
    private String janelasEstudoJson;

    @JsonProperty("ehRepresentanteTurma")
    private Boolean ehRepresentanteTurma = Boolean.FALSE;

    @JsonProperty("ativo")
    private Boolean ativo = Boolean.TRUE;
}

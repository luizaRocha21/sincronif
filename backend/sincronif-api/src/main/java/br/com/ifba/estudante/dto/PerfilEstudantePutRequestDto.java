package br.com.ifba.estudante.dto;

import br.com.ifba.infrastructure.mapper.LenientLocalTimeDeserializer;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

/**
 * DTO de requisição para atualização de perfil estudantil (@NotNull id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PerfilEstudantePutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador (id) do perfil estudantil é obrigatório para atualização.")
    private Long id;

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
    @NotNull(message = "O semestre atual é obrigatório.")
    @Min(value = 1, message = "O semestre atual deve ser no mínimo 1.")
    private Integer semestreAtual;

    @JsonProperty("cidadeResidencia")
    @NotBlank(message = "A cidade de residência é obrigatória.")
    @Size(min = 2, max = 100, message = "A cidade de residência deve ter entre 2 e 100 caracteres.")
    private String cidadeResidencia;

    @JsonProperty("utilizaTransporteIntermunicipal")
    @NotNull(message = "O indicador de transporte intermunicipal é obrigatório.")
    private Boolean utilizaTransporteIntermunicipal;

    @JsonProperty("tempoMedioDeslocamentoMin")
    @NotNull(message = "O tempo médio de deslocamento é obrigatório.")
    @Min(value = 0, message = "O tempo médio de deslocamento não pode ser negativo.")
    private Integer tempoMedioDeslocamentoMin;

    @JsonProperty("horarioSaidaCasa")
    @JsonDeserialize(using = LenientLocalTimeDeserializer.class)
    private LocalTime horarioSaidaCasa;

    @JsonProperty("meioTransporte")
    @Size(max = 60, message = "O meio de transporte deve ter no máximo 60 caracteres.")
    private String meioTransporte;

    @JsonProperty("acompanhamentoNapne")
    @NotNull(message = "O indicador de acompanhamento NAPNE é obrigatório.")
    private Boolean acompanhamentoNapne;

    @JsonProperty("janelasEstudoJson")
    private String janelasEstudoJson;

    @JsonProperty("ehRepresentanteTurma")
    @NotNull(message = "O indicador de representante de turma é obrigatório.")
    private Boolean ehRepresentanteTurma;

    @JsonProperty("ativo")
    @NotNull(message = "O status ativo/inativo do perfil estudantil é obrigatório.")
    private Boolean ativo;
}

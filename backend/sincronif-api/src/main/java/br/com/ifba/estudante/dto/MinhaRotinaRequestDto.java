package br.com.ifba.estudante.dto;

import br.com.ifba.infrastructure.mapper.LenientLocalTimeDeserializer;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

/**
 * DTO de requisição para autoatendimento da rotina de deslocamento do estudante autenticado
 * ({@code PUT/POST /estudantes/meu-perfil}), compatível com criação automática (UPSERT)
 * quando o usuário ainda não possui registro em {@code perfis_estudante} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class MinhaRotinaRequestDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("usuarioId")
    @JsonAlias({"usuario_id"})
    private Long usuarioId;

    @JsonProperty("cursoId")
    @JsonAlias({"curso_id"})
    private Long cursoId;

    @JsonProperty("cidadeResidencia")
    @JsonAlias({"cidade_residencia"})
    @NotBlank(message = "A cidade de residência é obrigatória.")
    @Size(min = 2, max = 100, message = "A cidade de residência deve ter entre 2 e 100 caracteres.")
    private String cidadeResidencia;

    @JsonProperty("utilizaTransporteIntermunicipal")
    @JsonAlias({"utiliza_transporte_intermunicipal"})
    private Boolean utilizaTransporteIntermunicipal;

    @JsonProperty("tempoMedioDeslocamentoMin")
    @JsonAlias({"tempo_medio_deslocamento_min"})
    @Min(value = 0, message = "O tempo médio de deslocamento não pode ser negativo.")
    private Integer tempoMedioDeslocamentoMin;

    @JsonProperty("horarioSaidaCasa")
    @JsonAlias({"horario_saida_casa"})
    @JsonDeserialize(using = LenientLocalTimeDeserializer.class)
    private LocalTime horarioSaidaCasa;

    @JsonProperty("meioTransporte")
    @JsonAlias({"meio_transporte"})
    @Size(max = 60, message = "O meio de transporte deve ter no máximo 60 caracteres.")
    private String meioTransporte;

    @JsonProperty("acompanhamentoNapne")
    @JsonAlias({"acompanhamento_napne"})
    private Boolean acompanhamentoNapne;

    @JsonProperty("janelasEstudoJson")
    @JsonAlias({"janelas_estudo_json"})
    private String janelasEstudoJson;
}

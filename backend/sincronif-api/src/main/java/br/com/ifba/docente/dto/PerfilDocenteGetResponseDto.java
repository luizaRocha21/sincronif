package br.com.ifba.docente.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de perfil docente (padrão PRG04).
 * Omite estritamente credenciais externas, tokens OAuth/Classroom e hashes de acesso.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PerfilDocenteGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("usuarioId")
    private Long usuarioId;

    @JsonProperty("nomeCompleto")
    private String nomeCompleto;

    @JsonProperty("nomeExibicao")
    private String nomeExibicao;

    @JsonProperty("docenteNome")
    private String docenteNome;

    @JsonProperty("siape")
    private String siape;

    @JsonProperty("titulacao")
    private String titulacao;

    @JsonProperty("areaAtuacao")
    private String areaAtuacao;

    @JsonProperty("regimeTrabalho")
    private String regimeTrabalho;

    @JsonProperty("salaAtendimento")
    private String salaAtendimento;

    @JsonProperty("lattesUrl")
    private String lattesUrl;

    @JsonProperty("ativo")
    private Boolean ativo;

    @JsonProperty("criadoEm")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizadoEm")
    private OffsetDateTime atualizadoEm;

    @JsonProperty("docente_nome")
    public String getDocenteNomeSnake() {
        return this.docenteNome;
    }
}

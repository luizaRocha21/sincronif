package br.com.ifba.usuario.controller;

import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.usuario.dto.UsuarioPostRequestDto;
import br.com.ifba.usuario.dto.UsuarioPutRequestDto;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração JUnit 5 + MockMvc + H2 para o CRUD completo (200/201/204)
 * e validação de erros 400 (Bean Validation + BusinessException) do {@link UsuarioController}.
 *
 * @author Equipe SincronIF
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@Transactional
@RequiredArgsConstructor
class UsuarioControllerTest {

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final UsuarioRepository usuarioRepository;

    @Test
    @DisplayName("Deve executar CRUD completo de usuário com status PRG04 (201/200/204) e sem expor hashAcesso")
    void deveExecutarCrudCompletoDeUsuarioComStatusPrg04ESemExporHashAcesso() throws Exception {
        UsuarioPostRequestDto postDto = new UsuarioPostRequestDto();
        postDto.setLogin("ana.ads.ifba");
        postDto.setEmail("ana.ads@ifba.edu.br");
        postDto.setHashAcesso("SenhaForte#2026");
        postDto.setNomeCompleto("Ana Beatriz Oliveira");
        postDto.setNomeExibicao("Ana Beatriz");
        postDto.setPapelPrincipal(PapelUsuarioEnum.ESTUDANTE);
        postDto.setTelefoneWhatsapp("74999112233");
        postDto.setAtivo(Boolean.TRUE);

        // 1. POST /usuarios/save -> 201 Created sem expor hashAcesso
        MvcResult saveResult = mockMvc.perform(post("/usuarios/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(postDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.login").value("ana.ads.ifba"))
                .andExpect(jsonPath("$.email").value("ana.ads@ifba.edu.br"))
                .andExpect(jsonPath("$.nomeCompleto").value("Ana Beatriz Oliveira"))
                .andExpect(jsonPath("$.papelPrincipal").value("ESTUDANTE"))
                .andExpect(jsonPath("$.hashAcesso").doesNotExist())
                .andReturn();

        JsonNode createdNode = objectMapper.readTree(saveResult.getResponse().getContentAsString());
        Long usuarioId = createdNode.get("id").asLong();

        // Verifica que o hash persistido no banco H2 foi codificado com BCrypt (nunca texto puro)
        Usuario persistido = usuarioRepository.findById(usuarioId).orElseThrow();
        assertThat(persistido.getHashAcesso()).startsWith("$2");
        assertThat(persistido.getHashAcesso()).isNotEqualTo("SenhaForte#2026");

        // 2. GET /usuarios/findbyid/{id} -> 200 OK
        mockMvc.perform(get("/usuarios/findbyid/{id}", usuarioId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(usuarioId))
                .andExpect(jsonPath("$.login").value("ana.ads.ifba"))
                .andExpect(jsonPath("$.hashAcesso").doesNotExist());

        // 3. GET /usuarios/findall -> 200 OK com paginação PRG04 (content)
        mockMvc.perform(get("/usuarios/findall")
                        .param("page", "0")
                        .param("size", "10")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[*].login", hasItem("ana.ads.ifba")))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(1)));

        // 4. PUT /usuarios/update -> 204 No Content preservando hashAcesso quando omitido
        UsuarioPutRequestDto putDto = new UsuarioPutRequestDto();
        putDto.setId(usuarioId);
        putDto.setLogin("ana.ads.ifba");
        putDto.setEmail("ana.oliveira@ifba.edu.br");
        putDto.setHashAcesso(null);
        putDto.setNomeCompleto("Ana Beatriz Oliveira Santos");
        putDto.setNomeExibicao("Ana Santos");
        putDto.setPapelPrincipal(PapelUsuarioEnum.MEMBRO_DA);
        putDto.setTelefoneWhatsapp("74999112233");
        putDto.setAtivo(Boolean.TRUE);

        mockMvc.perform(put("/usuarios/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(putDto)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/usuarios/findbyid/{id}", usuarioId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana.oliveira@ifba.edu.br"))
                .andExpect(jsonPath("$.nomeCompleto").value("Ana Beatriz Oliveira Santos"))
                .andExpect(jsonPath("$.papelPrincipal").value("MEMBRO_DA"));

        // 5. DELETE /usuarios/delete/{id} -> 204 No Content e consulta posterior retorna 400 BusinessException
        mockMvc.perform(delete("/usuarios/delete/{id}", usuarioId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/usuarios/findbyid/{id}", usuarioId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.error", notNullValue()));
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 com timestamp, status, error e mapa fields quando campos do POST forem inválidos")
    void deveRetornar400ComMapaFieldsQuandoPayloadInvalidoNoSave() throws Exception {
        UsuarioPostRequestDto invalido = new UsuarioPostRequestDto();
        invalido.setLogin("ab");
        invalido.setEmail("email-invalido-sem-arroba");
        invalido.setHashAcesso("123");
        invalido.setNomeCompleto("");
        invalido.setPapelPrincipal(null);

        mockMvc.perform(post("/usuarios/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Erro de validação nos campos informados."))
                .andExpect(jsonPath("$.fields.login", notNullValue()))
                .andExpect(jsonPath("$.fields.email", notNullValue()))
                .andExpect(jsonPath("$.fields.hashAcesso", notNullValue()))
                .andExpect(jsonPath("$.fields.nomeCompleto", notNullValue()))
                .andExpect(jsonPath("$.fields.papelPrincipal", notNullValue()));
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 com erro no campo id quando PUT /usuarios/update omitir id")
    void deveRetornar400QuandoIdNuloNoUpdate() throws Exception {
        UsuarioPutRequestDto putSemId = new UsuarioPutRequestDto();
        putSemId.setId(null);
        putSemId.setLogin("docente.ifba");
        putSemId.setEmail("docente@ifba.edu.br");
        putSemId.setNomeCompleto("Professor Teste");
        putSemId.setPapelPrincipal(PapelUsuarioEnum.DOCENTE);
        putSemId.setAtivo(Boolean.TRUE);

        mockMvc.perform(put("/usuarios/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(putSemId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fields.id", notNullValue()));
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 (BusinessException) ao tentar cadastrar usuário com login duplicado")
    void deveRetornar400QuandoLoginDuplicadoNoSave() throws Exception {
        UsuarioPostRequestDto primeiro = new UsuarioPostRequestDto();
        primeiro.setLogin("carlos.duplicado");
        primeiro.setEmail("carlos1@ifba.edu.br");
        primeiro.setHashAcesso("SenhaForte#2026");
        primeiro.setNomeCompleto("Carlos Eduardo Lima");
        primeiro.setPapelPrincipal(PapelUsuarioEnum.DOCENTE);
        primeiro.setAtivo(Boolean.TRUE);

        mockMvc.perform(post("/usuarios/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(primeiro)))
                .andExpect(status().isCreated());

        UsuarioPostRequestDto duplicado = new UsuarioPostRequestDto();
        duplicado.setLogin("carlos.duplicado");
        duplicado.setEmail("carlos2@ifba.edu.br");
        duplicado.setHashAcesso("SenhaForte#2026");
        duplicado.setNomeCompleto("Carlos Outro");
        duplicado.setPapelPrincipal(PapelUsuarioEnum.DOCENTE);
        duplicado.setAtivo(Boolean.TRUE);

        mockMvc.perform(post("/usuarios/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicado)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value(
                        "Já existe um usuário cadastrado com o login informado: carlos.duplicado"));
    }
}

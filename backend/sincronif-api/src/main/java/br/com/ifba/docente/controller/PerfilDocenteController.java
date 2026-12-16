package br.com.ifba.docente.controller;

import br.com.ifba.docente.dto.DocenteResumoResponseDto;
import br.com.ifba.docente.dto.PerfilDocenteGetResponseDto;
import br.com.ifba.docente.dto.PerfilDocentePostRequestDto;
import br.com.ifba.docente.dto.PerfilDocentePutRequestDto;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.service.PerfilDocenteIService;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Controlador REST para gerenciamento de perfis docentes (sem exposição de credenciais externas - padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/docentes")
@RequiredArgsConstructor
public class PerfilDocenteController {

    private final PerfilDocenteIService perfilDocenteService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista todos os docentes ativos cadastrados no sistema (id, usuarioId, nomeCompleto, titulacao,
     * areaAtuacao) ordenados alfabeticamente por nome — acessível por estudantes autenticados para
     * seleção de orientador de TCC.
     *
     * @author Equipe SincronIF
     * @apiNote Rota GET acessível por qualquer usuário autenticado (incluindo ESTUDANTE e MEMBRO_DA).
     * @return ResponseEntity contendo lista de DocenteResumoResponseDto ordenada por nome (200 OK).
     */
    @GetMapping(path = {"", "/ativos"}, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<DocenteResumoResponseDto>> listarAtivosOrdenadosPorNome() {
        List<DocenteResumoResponseDto> docentes = perfilDocenteService.listarDocentesAtivosOrdenadosPorNome();
        return ResponseEntity.status(HttpStatus.OK).body(docentes);
    }

    /**
     * Lista perfis docentes de forma paginada sem expor credenciais externas.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (paginado conforme padrão PRG04)
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de PerfilDocenteGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<PerfilDocenteGetResponseDto>> findAll(Pageable pageable) {
        Page<PerfilDocente> docentesPage = perfilDocenteService.findAll(pageable);
        Set<Long> usuarioIds = docentesPage.getContent().stream()
                .map(PerfilDocente::getUsuarioId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        Map<Long, br.com.ifba.usuario.entity.Usuario> usuariosPorId =
                perfilDocenteService.buscarUsuariosPorIds(usuarioIds);

        Page<PerfilDocenteGetResponseDto> page = docentesPage.map(docente -> {
            PerfilDocenteGetResponseDto dto = objectMapperUtil.map(docente, PerfilDocenteGetResponseDto.class);
            enriquecerNomeDocente(dto, usuariosPorId.get(docente.getUsuarioId()));
            return dto;
        });
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca um perfil docente pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do perfil docente.
     * @return ResponseEntity contendo PerfilDocenteGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PerfilDocenteGetResponseDto> findById(@PathVariable Long id) {
        PerfilDocente docente = perfilDocenteService.findById(id);
        PerfilDocenteGetResponseDto dto = objectMapperUtil.map(docente, PerfilDocenteGetResponseDto.class);
        if (docente.getUsuarioId() != null) {
            enriquecerNomeDocente(
                    dto,
                    perfilDocenteService.buscarUsuariosPorIds(List.of(docente.getUsuarioId()))
                            .get(docente.getUsuarioId()));
        }
        return ResponseEntity.status(HttpStatus.OK).body(dto);
    }

    /**
     * Cadastra um novo perfil docente após validação dos campos de entrada.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada do perfil docente.
     * @return ResponseEntity contendo o perfil salvo em DTO (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<PerfilDocenteGetResponseDto> save(
            @RequestBody @Valid PerfilDocentePostRequestDto dto) {
        PerfilDocente salvo = perfilDocenteService.save(
                objectMapperUtil.map(dto, PerfilDocente.class));
        PerfilDocenteGetResponseDto response = objectMapperUtil.map(salvo, PerfilDocenteGetResponseDto.class);
        if (salvo.getUsuarioId() != null) {
            enriquecerNomeDocente(
                    response,
                    perfilDocenteService.buscarUsuariosPorIds(List.of(salvo.getUsuarioId()))
                            .get(salvo.getUsuarioId()));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    private void enriquecerNomeDocente(
            PerfilDocenteGetResponseDto dto, br.com.ifba.usuario.entity.Usuario usuario) {
        if (usuario == null) {
            return;
        }
        String nomeCompleto = (usuario.getNomeCompleto() != null && !usuario.getNomeCompleto().isBlank())
                ? usuario.getNomeCompleto().trim()
                : usuario.getNomeExibicao();
        dto.setNomeCompleto(nomeCompleto);
        dto.setNomeExibicao(usuario.getNomeExibicao());
        dto.setDocenteNome(br.com.ifba.docente.service.PerfilDocenteService.formatarNomeDocenteReal(usuario));
    }

    /**
     * Atualiza os dados de um perfil docente existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados do perfil docente.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid PerfilDocentePutRequestDto dto) {
        perfilDocenteService.update(objectMapperUtil.map(dto, PerfilDocente.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove um perfil docente pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do perfil docente.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        perfilDocenteService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}

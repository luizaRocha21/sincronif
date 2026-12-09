package br.com.ifba.estudante.controller;

import br.com.ifba.estudante.dto.PerfilEstudanteDocenteResponseDto;
import br.com.ifba.estudante.dto.PerfilEstudanteGetResponseDto;
import br.com.ifba.estudante.dto.PerfilEstudantePostRequestDto;
import br.com.ifba.estudante.dto.PerfilEstudantePutRequestDto;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.service.PerfilEstudanteService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador REST para gerenciamento de perfis estudantis com projeção resumida LGPD
 * para consultas docentes e autoatendimento do estudante autenticado (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/estudantes")
@RequiredArgsConstructor
public class PerfilEstudanteController {

    private final PerfilEstudanteService perfilEstudanteService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista perfis estudantis completos de forma paginada (restrito a SUPER_ADMIN e ADMIN_CURSO no escopo).
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (paginado conforme padrão PRG04)
     * @param cursoId Identificador opcional do curso.
     * @param turmaBaseId Identificador opcional da turma base.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de PerfilEstudanteGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<PerfilEstudanteGetResponseDto>> findAll(
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            @RequestParam(name = "turmaBaseId", required = false) Long turmaBaseId,
            Pageable pageable) {
        Page<PerfilEstudante> perfisPage = buscarPaginaFiltrada(cursoId, turmaBaseId, pageable);
        Page<PerfilEstudanteGetResponseDto> page = perfisPage
                .map(perfil -> objectMapperUtil.map(perfil, PerfilEstudanteGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Consulta o perfil estudantil completo do próprio estudante autenticado.
     *
     * @author Equipe SincronIF
     * @apiNote Endpoint de autoatendimento LGPD derivado exclusivamente do token JWT (AuthContextHolder).
     * @return ResponseEntity contendo PerfilEstudanteGetResponseDto do próprio titular (200 OK).
     */
    @GetMapping(path = "/meu-perfil", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PerfilEstudanteGetResponseDto> buscarMeuPerfil() {
        PerfilEstudante perfil = perfilEstudanteService.buscarMeuPerfil();
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(perfil, PerfilEstudanteGetResponseDto.class));
    }

    /**
     * Atualiza os dados pessoais e de deslocamento do próprio estudante autenticado.
     *
     * @author Equipe SincronIF
     * @apiNote Endpoint de autoatendimento LGPD derivado exclusivamente do token JWT (AuthContextHolder).
     * @param dto Dados atualizados do perfil estudantil do titular.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/meu-perfil",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> atualizarMeuPerfil(@RequestBody @Valid PerfilEstudantePutRequestDto dto) {
        perfilEstudanteService.atualizarMeuPerfil(objectMapperUtil.map(dto, PerfilEstudante.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Lista perfis estudantis em formato resumido para consultas docentes conforme LGPD,
     * omitindo dados de deslocamento, residência, transporte, NAPNE e janelas privadas de estudo.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (projeção minimizada LGPD com validação de vínculo no curso)
     * @param cursoId Identificador opcional do curso.
     * @param turmaBaseId Identificador opcional da turma base.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de PerfilEstudanteDocenteResponseDto (200 OK).
     */
    @GetMapping(path = "/consulta-docente", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<PerfilEstudanteDocenteResponseDto>> findAllParaDocente(
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            @RequestParam(name = "turmaBaseId", required = false) Long turmaBaseId,
            Pageable pageable) {
        Page<PerfilEstudante> perfisPage = perfilEstudanteService
                .findAllParaDocente(cursoId, turmaBaseId, pageable);
        Page<PerfilEstudanteDocenteResponseDto> page = perfisPage
                .map(perfil -> objectMapperUtil.map(perfil, PerfilEstudanteDocenteResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Consulta um perfil estudantil resumido por ID para visualização docente conforme LGPD.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (projeção minimizada LGPD com validação de vínculo no curso)
     * @param id Identificador único do perfil estudantil.
     * @return ResponseEntity contendo PerfilEstudanteDocenteResponseDto (200 OK).
     */
    @GetMapping(path = "/consulta-docente/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PerfilEstudanteDocenteResponseDto> findByIdParaDocente(@PathVariable Long id) {
        PerfilEstudante perfil = perfilEstudanteService.findByIdParaDocente(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(perfil, PerfilEstudanteDocenteResponseDto.class));
    }

    /**
     * Busca um perfil estudantil completo pelo identificador único (restrito a SUPER_ADMIN e ADMIN_CURSO).
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do perfil estudantil.
     * @return ResponseEntity contendo PerfilEstudanteGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PerfilEstudanteGetResponseDto> findById(@PathVariable Long id) {
        PerfilEstudante perfil = perfilEstudanteService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(perfil, PerfilEstudanteGetResponseDto.class));
    }

    /**
     * Cadastra um novo perfil estudantil após validação dos campos de entrada.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada do perfil estudantil.
     * @return ResponseEntity contendo o perfil salvo em DTO (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<PerfilEstudanteGetResponseDto> save(
            @RequestBody @Valid PerfilEstudantePostRequestDto dto) {
        PerfilEstudante salvo = perfilEstudanteService.save(
                objectMapperUtil.map(dto, PerfilEstudante.class));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salvo, PerfilEstudanteGetResponseDto.class));
    }

    /**
     * Atualiza os dados de um perfil estudantil existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados do perfil estudantil.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid PerfilEstudantePutRequestDto dto) {
        perfilEstudanteService.update(objectMapperUtil.map(dto, PerfilEstudante.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove um perfil estudantil pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do perfil estudantil.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        perfilEstudanteService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    private Page<PerfilEstudante> buscarPaginaFiltrada(Long cursoId, Long turmaBaseId, Pageable pageable) {
        if (turmaBaseId != null) {
            return perfilEstudanteService.findByTurmaBaseId(turmaBaseId, pageable);
        }
        if (cursoId != null) {
            return perfilEstudanteService.findByCursoId(cursoId, pageable);
        }
        return perfilEstudanteService.findAll(pageable);
    }
}

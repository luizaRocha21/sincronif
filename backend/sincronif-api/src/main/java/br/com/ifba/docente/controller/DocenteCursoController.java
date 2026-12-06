package br.com.ifba.docente.controller;

import br.com.ifba.docente.dto.DocenteCursoGetResponseDto;
import br.com.ifba.docente.dto.DocenteCursoPostRequestDto;
import br.com.ifba.docente.dto.DocenteCursoPutRequestDto;
import br.com.ifba.docente.entity.DocenteCurso;
import br.com.ifba.docente.service.DocenteCursoIService;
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
 * Controlador REST para vínculos N:N entre docentes e cursos (atuação simultânea ADS/MIND - padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/docentes-cursos")
@RequiredArgsConstructor
public class DocenteCursoController {

    private final DocenteCursoIService docenteCursoService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista vínculos docente-curso de forma paginada, permitindo filtro por perfilDocenteId ou cursoId.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (paginado conforme padrão PRG04)
     * @param perfilDocenteId Identificador opcional do perfil docente.
     * @param cursoId Identificador opcional do curso.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de DocenteCursoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<DocenteCursoGetResponseDto>> findAll(
            @RequestParam(name = "perfilDocenteId", required = false) Long perfilDocenteId,
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            Pageable pageable) {
        Page<DocenteCurso> vinculosPage;
        if (perfilDocenteId != null) {
            vinculosPage = docenteCursoService.findByPerfilDocenteId(perfilDocenteId, pageable);
        } else if (cursoId != null) {
            vinculosPage = docenteCursoService.findByCursoId(cursoId, pageable);
        } else {
            vinculosPage = docenteCursoService.findAll(pageable);
        }

        Page<DocenteCursoGetResponseDto> page = vinculosPage
                .map(vinculo -> objectMapperUtil.map(vinculo, DocenteCursoGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca um vínculo docente-curso pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do vínculo.
     * @return ResponseEntity contendo DocenteCursoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DocenteCursoGetResponseDto> findById(@PathVariable Long id) {
        DocenteCurso vinculo = docenteCursoService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(vinculo, DocenteCursoGetResponseDto.class));
    }

    /**
     * Cadastra um novo vínculo docente-curso (atuação multi-curso).
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada do vínculo docente-curso.
     * @return ResponseEntity contendo o vínculo salvo em DTO (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<DocenteCursoGetResponseDto> save(
            @RequestBody @Valid DocenteCursoPostRequestDto dto) {
        DocenteCurso salvo = docenteCursoService.save(
                objectMapperUtil.map(dto, DocenteCurso.class));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salvo, DocenteCursoGetResponseDto.class));
    }

    /**
     * Atualiza um vínculo docente-curso existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados do vínculo docente-curso.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid DocenteCursoPutRequestDto dto) {
        docenteCursoService.update(objectMapperUtil.map(dto, DocenteCurso.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove um vínculo docente-curso pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do vínculo.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        docenteCursoService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}

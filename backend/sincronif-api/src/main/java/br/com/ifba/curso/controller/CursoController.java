package br.com.ifba.curso.controller;

import br.com.ifba.curso.dto.CursoGetResponseDto;
import br.com.ifba.curso.dto.CursoPostRequestDto;
import br.com.ifba.curso.dto.CursoPutRequestDto;
import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.service.CursoIService;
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
 * Controlador REST para gerenciamento dos cursos do SincronIF (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/cursos")
@RequiredArgsConstructor
public class CursoController {

    private final CursoIService cursoService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista cursos de forma paginada, permitindo filtragem opcional por modalidadeId.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (suporta ?modalidadeId={id} para filtragem por modalidade)
     * @param modalidadeId Identificador opcional da modalidade de ensino.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de CursoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<CursoGetResponseDto>> findAll(
            @RequestParam(name = "modalidadeId", required = false) Long modalidadeId,
            Pageable pageable) {
        Page<Curso> cursosPage = (modalidadeId != null)
                ? cursoService.findByModalidadeId(modalidadeId, pageable)
                : cursoService.findAll(pageable);

        Page<CursoGetResponseDto> page = cursosPage
                .map(curso -> objectMapperUtil.map(curso, CursoGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Lista cursos paginados filtrados por modalidade de ensino.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param modalidadeId Identificador da modalidade de ensino.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de CursoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbymodalidade/{modalidadeId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<CursoGetResponseDto>> findByModalidadeId(
            @PathVariable Long modalidadeId,
            Pageable pageable) {
        Page<CursoGetResponseDto> page = cursoService.findByModalidadeId(modalidadeId, pageable)
                .map(curso -> objectMapperUtil.map(curso, CursoGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca um curso pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do curso.
     * @return ResponseEntity contendo CursoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CursoGetResponseDto> findById(@PathVariable Long id) {
        Curso curso = cursoService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(curso, CursoGetResponseDto.class));
    }

    /**
     * Cadastra um novo curso após validação declarativa dos campos e unicidade da sigla.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada do curso.
     * @return ResponseEntity contendo o curso salvo em DTO (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<CursoGetResponseDto> save(@RequestBody @Valid CursoPostRequestDto dto) {
        Curso salvo = cursoService.save(objectMapperUtil.map(dto, Curso.class));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salvo, CursoGetResponseDto.class));
    }

    /**
     * Atualiza os dados de um curso existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados do curso.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid CursoPutRequestDto dto) {
        cursoService.update(objectMapperUtil.map(dto, Curso.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove um curso pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do curso.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        cursoService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}

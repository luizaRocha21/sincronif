package br.com.ifba.disciplina.controller;

import br.com.ifba.disciplina.dto.DisciplinaGetResponseDto;
import br.com.ifba.disciplina.dto.DisciplinaPostRequestDto;
import br.com.ifba.disciplina.dto.DisciplinaPutRequestDto;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.service.DisciplinaIService;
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
 * Controlador REST para gerenciamento de disciplinas e pré-requisitos N:N (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/disciplinas")
@RequiredArgsConstructor
public class DisciplinaController {

    private final DisciplinaIService disciplinaService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista disciplinas paginadas, com filtro opcional por cursoId.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (suporta ?cursoId={id} para filtragem por curso)
     * @param cursoId Identificador opcional do curso.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de DisciplinaGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<DisciplinaGetResponseDto>> findAll(
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            Pageable pageable) {
        Page<Disciplina> disciplinasPage = (cursoId != null)
                ? disciplinaService.findByCursoId(cursoId, pageable)
                : disciplinaService.findAll(pageable);

        Page<DisciplinaGetResponseDto> page = disciplinasPage
                .map(disciplina -> objectMapperUtil.map(disciplina, DisciplinaGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Lista disciplinas paginadas pertencentes a um curso específico.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param cursoId Identificador único do curso.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de DisciplinaGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbycurso/{cursoId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<DisciplinaGetResponseDto>> findByCursoId(
            @PathVariable Long cursoId,
            Pageable pageable) {
        Page<DisciplinaGetResponseDto> page = disciplinaService.findByCursoId(cursoId, pageable)
                .map(disciplina -> objectMapperUtil.map(disciplina, DisciplinaGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca uma disciplina pelo identificador único, incluindo seus pré-requisitos.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da disciplina.
     * @return ResponseEntity contendo DisciplinaGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DisciplinaGetResponseDto> findById(@PathVariable Long id) {
        Disciplina disciplina = disciplinaService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(disciplina, DisciplinaGetResponseDto.class));
    }

    /**
     * Cadastra uma nova disciplina e seus pré-requisitos N:N.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada da disciplina.
     * @return ResponseEntity contendo a disciplina cadastrada (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<DisciplinaGetResponseDto> save(@RequestBody @Valid DisciplinaPostRequestDto dto) {
        Disciplina salva = disciplinaService.save(objectMapperUtil.map(dto, Disciplina.class));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salva, DisciplinaGetResponseDto.class));
    }

    /**
     * Atualiza os dados e a lista de pré-requisitos de uma disciplina existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados da disciplina.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid DisciplinaPutRequestDto dto) {
        disciplinaService.update(objectMapperUtil.map(dto, Disciplina.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove uma disciplina e seus vínculos de pré-requisito pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da disciplina.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        disciplinaService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}

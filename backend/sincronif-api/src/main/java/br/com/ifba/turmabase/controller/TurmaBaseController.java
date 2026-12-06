package br.com.ifba.turmabase.controller;

import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.turmabase.dto.TurmaBaseGetResponseDto;
import br.com.ifba.turmabase.dto.TurmaBasePostRequestDto;
import br.com.ifba.turmabase.dto.TurmaBasePutRequestDto;
import br.com.ifba.turmabase.entity.TurmaBase;
import br.com.ifba.turmabase.service.TurmaBaseIService;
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
 * Controlador REST para gerenciamento das turmas base do SincronIF (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/turmas-base")
@RequiredArgsConstructor
public class TurmaBaseController {

    private final TurmaBaseIService turmaBaseService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista turmas base de forma paginada, permitindo filtragem opcional por cursoId.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (paginado conforme padrão PRG04)
     * @param cursoId Identificador opcional do curso para filtragem.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de TurmaBaseGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<TurmaBaseGetResponseDto>> findAll(
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            Pageable pageable) {
        Page<TurmaBase> turmasPage = (cursoId != null)
                ? turmaBaseService.findByCursoId(cursoId, pageable)
                : turmaBaseService.findAll(pageable);

        Page<TurmaBaseGetResponseDto> page = turmasPage
                .map(turma -> objectMapperUtil.map(turma, TurmaBaseGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca uma turma base pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da turma base.
     * @return ResponseEntity contendo TurmaBaseGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<TurmaBaseGetResponseDto> findById(@PathVariable Long id) {
        TurmaBase turmaBase = turmaBaseService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(turmaBase, TurmaBaseGetResponseDto.class));
    }

    /**
     * Cadastra uma nova turma base após validação dos campos de entrada.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada da turma base.
     * @return ResponseEntity contendo a turma base salva em DTO (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<TurmaBaseGetResponseDto> save(
            @RequestBody @Valid TurmaBasePostRequestDto dto) {
        TurmaBase salva = turmaBaseService.save(objectMapperUtil.map(dto, TurmaBase.class));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salva, TurmaBaseGetResponseDto.class));
    }

    /**
     * Atualiza os dados de uma turma base existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados da turma base.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid TurmaBasePutRequestDto dto) {
        turmaBaseService.update(objectMapperUtil.map(dto, TurmaBase.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove uma turma base pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da turma base.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        turmaBaseService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}

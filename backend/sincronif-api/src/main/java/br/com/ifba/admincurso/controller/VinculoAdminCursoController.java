package br.com.ifba.admincurso.controller;

import br.com.ifba.admincurso.dto.VinculoAdminCursoGetResponseDto;
import br.com.ifba.admincurso.dto.VinculoAdminCursoPostRequestDto;
import br.com.ifba.admincurso.dto.VinculoAdminCursoPutRequestDto;
import br.com.ifba.admincurso.entity.VinculoAdminCurso;
import br.com.ifba.admincurso.service.VinculoAdminCursoIService;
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
 * Controlador REST para gerenciamento de vínculos de administradores/coordenadores de curso (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/admins-curso")
@RequiredArgsConstructor
public class VinculoAdminCursoController {

    private final VinculoAdminCursoIService vinculoAdminCursoService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista vínculos de administradores de curso de forma paginada.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (paginado conforme padrão PRG04)
     * @param usuarioId Identificador opcional do usuário.
     * @param cursoId Identificador opcional do curso.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de VinculoAdminCursoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<VinculoAdminCursoGetResponseDto>> findAll(
            @RequestParam(name = "usuarioId", required = false) Long usuarioId,
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            Pageable pageable) {
        Page<VinculoAdminCurso> vinculosPage;
        if (usuarioId != null) {
            vinculosPage = vinculoAdminCursoService.findByUsuarioId(usuarioId, pageable);
        } else if (cursoId != null) {
            vinculosPage = vinculoAdminCursoService.findByCursoId(cursoId, pageable);
        } else {
            vinculosPage = vinculoAdminCursoService.findAll(pageable);
        }

        Page<VinculoAdminCursoGetResponseDto> page = vinculosPage.map(this::converterParaResponseDto);
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca um vínculo de administrador de curso pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do vínculo.
     * @return ResponseEntity contendo VinculoAdminCursoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<VinculoAdminCursoGetResponseDto> findById(@PathVariable Long id) {
        VinculoAdminCurso vinculo = vinculoAdminCursoService.findById(id);
        return ResponseEntity.status(HttpStatus.OK).body(converterParaResponseDto(vinculo));
    }

    /**
     * Cadastra um novo vínculo de administrador de curso.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada do vínculo.
     * @return ResponseEntity contendo o vínculo salvo em DTO (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<VinculoAdminCursoGetResponseDto> save(
            @RequestBody @Valid VinculoAdminCursoPostRequestDto dto) {
        VinculoAdminCurso salvo = vinculoAdminCursoService.save(
                objectMapperUtil.map(dto, VinculoAdminCurso.class));
        return ResponseEntity.status(HttpStatus.CREATED).body(converterParaResponseDto(salvo));
    }

    /**
     * Atualiza os dados de um vínculo de administrador de curso existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados do vínculo.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid VinculoAdminCursoPutRequestDto dto) {
        vinculoAdminCursoService.update(objectMapperUtil.map(dto, VinculoAdminCurso.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove um vínculo de administrador de curso pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do vínculo.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        vinculoAdminCursoService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    private VinculoAdminCursoGetResponseDto converterParaResponseDto(VinculoAdminCurso vinculo) {
        VinculoAdminCursoGetResponseDto dto =
                objectMapperUtil.map(vinculo, VinculoAdminCursoGetResponseDto.class);
        dto.setVigente(vinculo.estaVigente());
        return dto;
    }
}

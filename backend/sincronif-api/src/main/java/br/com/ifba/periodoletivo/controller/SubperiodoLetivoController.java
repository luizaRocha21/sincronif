package br.com.ifba.periodoletivo.controller;

import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.periodoletivo.dto.SubperiodoLetivoGetResponseDto;
import br.com.ifba.periodoletivo.dto.SubperiodoLetivoPostRequestDto;
import br.com.ifba.periodoletivo.dto.SubperiodoLetivoPutRequestDto;
import br.com.ifba.periodoletivo.entity.SubperiodoLetivo;
import br.com.ifba.periodoletivo.service.SubperiodoLetivoIService;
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
 * Controlador REST para gerenciamento dos subperíodos letivos do SincronIF (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/subperiodos-letivos")
@RequiredArgsConstructor
public class SubperiodoLetivoController {

    private final SubperiodoLetivoIService subperiodoLetivoService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista subperíodos letivos de forma paginada, permitindo filtragem opcional por periodoLetivoId.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (paginado conforme padrão PRG04)
     * @param periodoLetivoId Identificador opcional do período letivo.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de SubperiodoLetivoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<SubperiodoLetivoGetResponseDto>> findAll(
            @RequestParam(name = "periodoLetivoId", required = false) Long periodoLetivoId,
            Pageable pageable) {
        Page<SubperiodoLetivo> subperiodosPage = (periodoLetivoId != null)
                ? subperiodoLetivoService.findByPeriodoLetivoId(periodoLetivoId, pageable)
                : subperiodoLetivoService.findAll(pageable);

        Page<SubperiodoLetivoGetResponseDto> page = subperiodosPage
                .map(subperiodo -> objectMapperUtil.map(subperiodo, SubperiodoLetivoGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca um subperíodo letivo pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do subperíodo letivo.
     * @return ResponseEntity contendo SubperiodoLetivoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SubperiodoLetivoGetResponseDto> findById(@PathVariable Long id) {
        SubperiodoLetivo subperiodo = subperiodoLetivoService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(subperiodo, SubperiodoLetivoGetResponseDto.class));
    }

    /**
     * Cadastra um novo subperíodo letivo após validação declarativa dos campos.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada do subperíodo letivo.
     * @return ResponseEntity contendo o subperíodo salvo em DTO (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<SubperiodoLetivoGetResponseDto> save(
            @RequestBody @Valid SubperiodoLetivoPostRequestDto dto) {
        SubperiodoLetivo salvo = subperiodoLetivoService.save(
                objectMapperUtil.map(dto, SubperiodoLetivo.class));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salvo, SubperiodoLetivoGetResponseDto.class));
    }

    /**
     * Atualiza os dados de um subperíodo letivo existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados do subperíodo letivo.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid SubperiodoLetivoPutRequestDto dto) {
        subperiodoLetivoService.update(objectMapperUtil.map(dto, SubperiodoLetivo.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove um subperíodo letivo pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do subperíodo letivo.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        subperiodoLetivoService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}

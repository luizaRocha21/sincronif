package br.com.ifba.periodoletivo.controller;

import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.periodoletivo.dto.SabadoReferenciaGetResponseDto;
import br.com.ifba.periodoletivo.dto.SabadoReferenciaPostRequestDto;
import br.com.ifba.periodoletivo.dto.SabadoReferenciaPutRequestDto;
import br.com.ifba.periodoletivo.entity.SabadoReferencia;
import br.com.ifba.periodoletivo.service.SabadoReferenciaIService;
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
 * Controlador REST para gerenciamento dos sábados letivos de referência (diaSemanaSubstituido 1..5 - padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/sabados-referencia")
@RequiredArgsConstructor
public class SabadoReferenciaController {

    private final SabadoReferenciaIService sabadoReferenciaService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista sábados de referência de forma paginada, permitindo filtragem opcional por periodoLetivoId.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (paginado conforme padrão PRG04)
     * @param periodoLetivoId Identificador opcional do período letivo.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de SabadoReferenciaGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<SabadoReferenciaGetResponseDto>> findAll(
            @RequestParam(name = "periodoLetivoId", required = false) Long periodoLetivoId,
            Pageable pageable) {
        Page<SabadoReferencia> sabadosPage = (periodoLetivoId != null)
                ? sabadoReferenciaService.findByPeriodoLetivoId(periodoLetivoId, pageable)
                : sabadoReferenciaService.findAll(pageable);

        Page<SabadoReferenciaGetResponseDto> page = sabadosPage
                .map(sabado -> objectMapperUtil.map(sabado, SabadoReferenciaGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca um sábado de referência pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do sábado de referência.
     * @return ResponseEntity contendo SabadoReferenciaGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SabadoReferenciaGetResponseDto> findById(@PathVariable Long id) {
        SabadoReferencia sabado = sabadoReferenciaService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(sabado, SabadoReferenciaGetResponseDto.class));
    }

    /**
     * Cadastra um novo sábado letivo de referência com validação de diaSemanaSubstituido (1..5).
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada do sábado de referência.
     * @return ResponseEntity contendo o sábado salvo em DTO (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<SabadoReferenciaGetResponseDto> save(
            @RequestBody @Valid SabadoReferenciaPostRequestDto dto) {
        SabadoReferencia salvo = sabadoReferenciaService.save(
                objectMapperUtil.map(dto, SabadoReferencia.class));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salvo, SabadoReferenciaGetResponseDto.class));
    }

    /**
     * Atualiza os dados de um sábado de referência existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados do sábado de referência.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid SabadoReferenciaPutRequestDto dto) {
        sabadoReferenciaService.update(objectMapperUtil.map(dto, SabadoReferencia.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove um sábado de referência pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do sábado de referência.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        sabadoReferenciaService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}

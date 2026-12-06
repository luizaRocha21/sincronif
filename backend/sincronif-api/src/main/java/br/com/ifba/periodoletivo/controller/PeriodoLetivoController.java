package br.com.ifba.periodoletivo.controller;

import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.periodoletivo.dto.PeriodoLetivoGetResponseDto;
import br.com.ifba.periodoletivo.dto.PeriodoLetivoPostRequestDto;
import br.com.ifba.periodoletivo.dto.PeriodoLetivoPutRequestDto;
import br.com.ifba.periodoletivo.entity.PeriodoLetivo;
import br.com.ifba.periodoletivo.service.PeriodoLetivoIService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.util.Map;

/**
 * Controlador REST para gerenciamento dos períodos letivos do SincronIF (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/periodos-letivos")
@RequiredArgsConstructor
public class PeriodoLetivoController {

    private final PeriodoLetivoIService periodoLetivoService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista períodos letivos de forma paginada, permitindo filtragem opcional por modalidadeId.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (paginado conforme padrão PRG04)
     * @param modalidadeId Identificador opcional da modalidade de ensino.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de PeriodoLetivoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<PeriodoLetivoGetResponseDto>> findAll(
            @RequestParam(name = "modalidadeId", required = false) Long modalidadeId,
            Pageable pageable) {
        Page<PeriodoLetivo> periodosPage = (modalidadeId != null)
                ? periodoLetivoService.findByModalidadeId(modalidadeId, pageable)
                : periodoLetivoService.findAll(pageable);

        Page<PeriodoLetivoGetResponseDto> page = periodosPage
                .map(periodo -> objectMapperUtil.map(periodo, PeriodoLetivoGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca um período letivo pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do período letivo.
     * @return ResponseEntity contendo PeriodoLetivoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PeriodoLetivoGetResponseDto> findById(@PathVariable Long id) {
        PeriodoLetivo periodo = periodoLetivoService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(periodo, PeriodoLetivoGetResponseDto.class));
    }

    /**
     * Verifica se uma data específica é dia letivo no período letivo informado.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param periodoId Identificador do período letivo.
     * @param data Data a verificar no formato ISO (yyyy-MM-dd).
     * @return ResponseEntity contendo o resultado booleano da verificação (200 OK).
     */
    @GetMapping(path = "/{periodoId}/eh-dia-letivo", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> ehDiaLetivo(
            @PathVariable Long periodoId,
            @RequestParam(name = "data") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        boolean letivo = periodoLetivoService.ehDiaLetivo(periodoId, data);
        return ResponseEntity.status(HttpStatus.OK).body(Map.of(
                "periodoId", periodoId,
                "data", data,
                "ehDiaLetivo", letivo
        ));
    }

    /**
     * Cadastra um novo período letivo após validação declarativa dos campos.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada do período letivo.
     * @return ResponseEntity contendo o período letivo salvo em DTO (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<PeriodoLetivoGetResponseDto> save(
            @RequestBody @Valid PeriodoLetivoPostRequestDto dto) {
        PeriodoLetivo salvo = periodoLetivoService.save(
                objectMapperUtil.map(dto, PeriodoLetivo.class));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salvo, PeriodoLetivoGetResponseDto.class));
    }

    /**
     * Atualiza os dados de um período letivo existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados do período letivo.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid PeriodoLetivoPutRequestDto dto) {
        periodoLetivoService.update(objectMapperUtil.map(dto, PeriodoLetivo.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove um período letivo pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do período letivo.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        periodoLetivoService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}

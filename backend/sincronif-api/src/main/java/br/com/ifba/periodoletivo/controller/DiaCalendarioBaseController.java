package br.com.ifba.periodoletivo.controller;

import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.periodoletivo.dto.DiaCalendarioBaseGetResponseDto;
import br.com.ifba.periodoletivo.dto.DiaCalendarioBasePostRequestDto;
import br.com.ifba.periodoletivo.dto.DiaCalendarioBasePutRequestDto;
import br.com.ifba.periodoletivo.entity.DiaCalendarioBase;
import br.com.ifba.periodoletivo.service.DiaCalendarioBaseIService;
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
 * Controlador REST para gerenciamento dos dias do calendário acadêmico base (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/dias-calendario-base")
@RequiredArgsConstructor
public class DiaCalendarioBaseController {

    private final DiaCalendarioBaseIService diaCalendarioBaseService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista dias do calendário base de forma paginada, permitindo filtragem opcional por periodoLetivoId.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (paginado conforme padrão PRG04)
     * @param periodoLetivoId Identificador opcional do período letivo.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de DiaCalendarioBaseGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<DiaCalendarioBaseGetResponseDto>> findAll(
            @RequestParam(name = "periodoLetivoId", required = false) Long periodoLetivoId,
            Pageable pageable) {
        Page<DiaCalendarioBase> diasPage = (periodoLetivoId != null)
                ? diaCalendarioBaseService.findByPeriodoLetivoId(periodoLetivoId, pageable)
                : diaCalendarioBaseService.findAll(pageable);

        Page<DiaCalendarioBaseGetResponseDto> page = diasPage
                .map(dia -> objectMapperUtil.map(dia, DiaCalendarioBaseGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca um dia do calendário base pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do dia do calendário base.
     * @return ResponseEntity contendo DiaCalendarioBaseGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DiaCalendarioBaseGetResponseDto> findById(@PathVariable Long id) {
        DiaCalendarioBase dia = diaCalendarioBaseService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(dia, DiaCalendarioBaseGetResponseDto.class));
    }

    /**
     * Verifica se uma data é dia letivo em um determinado período letivo.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (ex.: GET /dias-calendario-base/eh-dia-letivo?periodoId=1&data=2026-04-21)
     * @param periodoId Identificador do período letivo.
     * @param data Data a verificar no formato ISO (yyyy-MM-dd).
     * @return ResponseEntity contendo o resultado booleano da verificação (200 OK).
     */
    @GetMapping(path = "/eh-dia-letivo", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> ehDiaLetivo(
            @RequestParam(name = "periodoId") Long periodoId,
            @RequestParam(name = "data") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        boolean letivo = diaCalendarioBaseService.ehDiaLetivo(periodoId, data);
        return ResponseEntity.status(HttpStatus.OK).body(Map.of(
                "periodoId", periodoId,
                "data", data,
                "ehDiaLetivo", letivo
        ));
    }

    /**
     * Cadastra um novo registro de dia no calendário base institucional.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada do dia do calendário.
     * @return ResponseEntity contendo o registro salvo em DTO (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<DiaCalendarioBaseGetResponseDto> save(
            @RequestBody @Valid DiaCalendarioBasePostRequestDto dto) {
        DiaCalendarioBase salvo = diaCalendarioBaseService.save(
                objectMapperUtil.map(dto, DiaCalendarioBase.class));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salvo, DiaCalendarioBaseGetResponseDto.class));
    }

    /**
     * Atualiza os dados de um dia do calendário base existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados do dia do calendário.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid DiaCalendarioBasePutRequestDto dto) {
        diaCalendarioBaseService.update(objectMapperUtil.map(dto, DiaCalendarioBase.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove um dia do calendário base pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do dia do calendário base.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        diaCalendarioBaseService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}

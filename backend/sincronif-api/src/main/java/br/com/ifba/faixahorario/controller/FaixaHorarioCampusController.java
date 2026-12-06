package br.com.ifba.faixahorario.controller;

import br.com.ifba.faixahorario.dto.FaixaHorarioCampusGetResponseDto;
import br.com.ifba.faixahorario.dto.FaixaHorarioCampusPostRequestDto;
import br.com.ifba.faixahorario.dto.FaixaHorarioCampusPutRequestDto;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.service.FaixaHorarioCampusIService;
import br.com.ifba.infrastructure.enums.TurnoEnum;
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
 * Controlador REST para gerenciamento das faixas de horário do campus e tradução de códigos SUAP (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/faixas-horario")
@RequiredArgsConstructor
public class FaixaHorarioCampusController {

    private final FaixaHorarioCampusIService faixaHorarioCampusService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista as faixas de horário do campus de forma paginada.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (paginado conforme padrão PRG04)
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de FaixaHorarioCampusGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<FaixaHorarioCampusGetResponseDto>> findAll(Pageable pageable) {
        Page<FaixaHorarioCampusGetResponseDto> page = faixaHorarioCampusService.findAll(pageable)
                .map(faixa -> objectMapperUtil.map(faixa, FaixaHorarioCampusGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca uma faixa de horário pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da faixa de horário.
     * @return ResponseEntity contendo FaixaHorarioCampusGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<FaixaHorarioCampusGetResponseDto> findById(@PathVariable Long id) {
        FaixaHorarioCampus faixa = faixaHorarioCampusService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(faixa, FaixaHorarioCampusGetResponseDto.class));
    }

    /**
     * Traduz um código de horário no padrão SUAP (ex.: N12, 24N12) para a faixa de horário do campus.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (ex.: GET /faixas-horario/traduzir-suap?codigo=N12&turno=NOTURNO)
     * @param codigo Código SUAP da faixa de horário.
     * @param turno Turno opcional para restringir/validar a tradução.
     * @return ResponseEntity contendo FaixaHorarioCampusGetResponseDto (200 OK).
     */
    @GetMapping(path = "/traduzir-suap", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<FaixaHorarioCampusGetResponseDto> traduzirSuap(
            @RequestParam(name = "codigo") String codigo,
            @RequestParam(name = "turno", required = false) TurnoEnum turno) {
        FaixaHorarioCampus faixa = faixaHorarioCampusService.traduzirSuap(codigo, turno);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(faixa, FaixaHorarioCampusGetResponseDto.class));
    }

    /**
     * Cadastra uma nova faixa de horário validando que horaFim seja posterior a horaInicio.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada da faixa de horário.
     * @return ResponseEntity contendo a faixa salva em DTO (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<FaixaHorarioCampusGetResponseDto> save(
            @RequestBody @Valid FaixaHorarioCampusPostRequestDto dto) {
        FaixaHorarioCampus salva = faixaHorarioCampusService.save(
                objectMapperUtil.map(dto, FaixaHorarioCampus.class));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salva, FaixaHorarioCampusGetResponseDto.class));
    }

    /**
     * Atualiza os dados de uma faixa de horário existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados da faixa de horário.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid FaixaHorarioCampusPutRequestDto dto) {
        faixaHorarioCampusService.update(objectMapperUtil.map(dto, FaixaHorarioCampus.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove uma faixa de horário pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da faixa de horário.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        faixaHorarioCampusService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}

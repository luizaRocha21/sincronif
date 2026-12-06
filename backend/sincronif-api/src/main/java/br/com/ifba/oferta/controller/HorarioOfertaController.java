package br.com.ifba.oferta.controller;

import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.oferta.dto.HorarioOfertaGetResponseDto;
import br.com.ifba.oferta.dto.HorarioOfertaPostRequestDto;
import br.com.ifba.oferta.dto.HorarioOfertaPutRequestDto;
import br.com.ifba.oferta.entity.HorarioOferta;
import br.com.ifba.oferta.service.HorarioOfertaIService;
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
 * Controlador REST para gerenciamento da grade semanal (HorarioOferta) das ofertas de disciplina (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/horarios-oferta")
@RequiredArgsConstructor
public class HorarioOfertaController {

    private final HorarioOfertaIService horarioOfertaService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista horários de oferta paginados, com filtro opcional por ofertaDisciplinaId.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param ofertaDisciplinaId Identificador opcional da oferta de disciplina.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de HorarioOfertaGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<HorarioOfertaGetResponseDto>> findAll(
            @RequestParam(name = "ofertaDisciplinaId", required = false) Long ofertaDisciplinaId,
            Pageable pageable) {
        Page<HorarioOferta> horariosPage = (ofertaDisciplinaId != null)
                ? horarioOfertaService.findByOfertaDisciplinaId(ofertaDisciplinaId, pageable)
                : horarioOfertaService.findAll(pageable);

        Page<HorarioOfertaGetResponseDto> page = horariosPage
                .map(horario -> objectMapperUtil.map(horario, HorarioOfertaGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca um horário de oferta pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do horário de oferta.
     * @return ResponseEntity contendo HorarioOfertaGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<HorarioOfertaGetResponseDto> findById(@PathVariable Long id) {
        HorarioOferta horario = horarioOfertaService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(horario, HorarioOfertaGetResponseDto.class));
    }

    /**
     * Cadastra um novo horário semanal para uma oferta de disciplina.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada do horário de oferta.
     * @return ResponseEntity contendo o horário cadastrado (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<HorarioOfertaGetResponseDto> save(
            @RequestBody @Valid HorarioOfertaPostRequestDto dto) {
        HorarioOferta salvo = horarioOfertaService.save(objectMapperUtil.map(dto, HorarioOferta.class));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salvo, HorarioOfertaGetResponseDto.class));
    }

    /**
     * Atualiza um horário semanal de oferta existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados do horário de oferta.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid HorarioOfertaPutRequestDto dto) {
        horarioOfertaService.update(objectMapperUtil.map(dto, HorarioOferta.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove um horário semanal de oferta pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do horário de oferta.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        horarioOfertaService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}

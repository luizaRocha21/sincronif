package br.com.ifba.mandatoda.controller;

import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.mandatoda.dto.MandatoDAGetResponseDto;
import br.com.ifba.mandatoda.dto.MandatoDAPostRequestDto;
import br.com.ifba.mandatoda.dto.MandatoDAPutRequestDto;
import br.com.ifba.mandatoda.entity.MandatoDA;
import br.com.ifba.mandatoda.service.MandatoDAIService;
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
 * Controlador REST para gerenciamento de mandatos do Diretório Acadêmico (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/mandatos-da")
@RequiredArgsConstructor
public class MandatoDAController {

    private final MandatoDAIService mandatoDAService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista mandatos do DA de forma paginada com cálculo dinâmico de vigência.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (paginado conforme padrão PRG04)
     * @param cursoId Identificador opcional do curso.
     * @param perfilEstudanteId Identificador opcional do perfil estudantil.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de MandatoDAGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<MandatoDAGetResponseDto>> findAll(
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            @RequestParam(name = "perfilEstudanteId", required = false) Long perfilEstudanteId,
            Pageable pageable) {
        Page<MandatoDA> mandatosPage;
        if (perfilEstudanteId != null) {
            mandatosPage = mandatoDAService.findByPerfilEstudanteId(perfilEstudanteId, pageable);
        } else if (cursoId != null) {
            mandatosPage = mandatoDAService.findByCursoId(cursoId, pageable);
        } else {
            mandatosPage = mandatoDAService.findAll(pageable);
        }

        Page<MandatoDAGetResponseDto> page = mandatosPage.map(this::converterParaResponseDto);
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca um mandato do DA pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do mandato do DA.
     * @return ResponseEntity contendo MandatoDAGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MandatoDAGetResponseDto> findById(@PathVariable Long id) {
        MandatoDA mandato = mandatoDAService.findById(id);
        return ResponseEntity.status(HttpStatus.OK).body(converterParaResponseDto(mandato));
    }

    /**
     * Cadastra um novo mandato do Diretório Acadêmico vinculado ao perfil estudantil existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada do mandato do DA.
     * @return ResponseEntity contendo o mandato salvo em DTO (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<MandatoDAGetResponseDto> save(
            @RequestBody @Valid MandatoDAPostRequestDto dto) {
        MandatoDA salvo = mandatoDAService.save(objectMapperUtil.map(dto, MandatoDA.class));
        return ResponseEntity.status(HttpStatus.CREATED).body(converterParaResponseDto(salvo));
    }

    /**
     * Atualiza os dados de um mandato do DA existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados do mandato do DA.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid MandatoDAPutRequestDto dto) {
        mandatoDAService.update(objectMapperUtil.map(dto, MandatoDA.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove um mandato do DA pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do mandato do DA.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        mandatoDAService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    private MandatoDAGetResponseDto converterParaResponseDto(MandatoDA mandato) {
        MandatoDAGetResponseDto dto = objectMapperUtil.map(mandato, MandatoDAGetResponseDto.class);
        dto.setVigente(mandato.estaVigente());
        return dto;
    }
}

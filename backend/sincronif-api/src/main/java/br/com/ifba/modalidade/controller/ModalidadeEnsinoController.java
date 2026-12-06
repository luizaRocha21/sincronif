package br.com.ifba.modalidade.controller;

import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.modalidade.dto.ModalidadeEnsinoGetResponseDto;
import br.com.ifba.modalidade.dto.ModalidadeEnsinoPostRequestDto;
import br.com.ifba.modalidade.dto.ModalidadeEnsinoPutRequestDto;
import br.com.ifba.modalidade.entity.ModalidadeEnsino;
import br.com.ifba.modalidade.service.ModalidadeEnsinoIService;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador REST para gerenciamento das modalidades de ensino do SincronIF (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/modalidades")
@RequiredArgsConstructor
public class ModalidadeEnsinoController {

    private final ModalidadeEnsinoIService modalidadeEnsinoService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista modalidades de ensino de forma paginada.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (paginado conforme padrão PRG04)
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de ModalidadeEnsinoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<ModalidadeEnsinoGetResponseDto>> findAll(Pageable pageable) {
        Page<ModalidadeEnsinoGetResponseDto> page = modalidadeEnsinoService.findAll(pageable)
                .map(modalidade -> objectMapperUtil.map(modalidade, ModalidadeEnsinoGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca uma modalidade de ensino pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da modalidade de ensino.
     * @return ResponseEntity contendo ModalidadeEnsinoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ModalidadeEnsinoGetResponseDto> findById(@PathVariable Long id) {
        ModalidadeEnsino modalidade = modalidadeEnsinoService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(modalidade, ModalidadeEnsinoGetResponseDto.class));
    }

    /**
     * Cadastra uma nova modalidade de ensino após validação dos campos de entrada.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada da modalidade de ensino.
     * @return ResponseEntity contendo a modalidade salva em DTO (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<ModalidadeEnsinoGetResponseDto> save(
            @RequestBody @Valid ModalidadeEnsinoPostRequestDto dto) {
        ModalidadeEnsino salva = modalidadeEnsinoService.save(
                objectMapperUtil.map(dto, ModalidadeEnsino.class));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salva, ModalidadeEnsinoGetResponseDto.class));
    }

    /**
     * Atualiza os dados de uma modalidade de ensino existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados da modalidade de ensino.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid ModalidadeEnsinoPutRequestDto dto) {
        modalidadeEnsinoService.update(objectMapperUtil.map(dto, ModalidadeEnsino.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove uma modalidade de ensino pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da modalidade de ensino.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        modalidadeEnsinoService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}

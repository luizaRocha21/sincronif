package br.com.ifba.push.controller;

import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.push.dto.AssinaturaPushGetResponseDto;
import br.com.ifba.push.dto.AssinaturaPushPostRequestDto;
import br.com.ifba.push.dto.AssinaturaPushPutRequestDto;
import br.com.ifba.push.entity.AssinaturaPush;
import br.com.ifba.push.service.AssinaturaPushIService;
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
 * Controlador REST para gerenciamento de assinaturas Web Push PWA (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/assinaturas-push")
@RequiredArgsConstructor
public class AssinaturaPushController {

    private final AssinaturaPushIService assinaturaPushService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista assinaturas Web Push de forma paginada, com filtro opcional por usuarioId.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (omite chaves p256dh_key e auth_key nos DTOs de saída)
     * @param usuarioId Identificador opcional do usuário.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de AssinaturaPushGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<AssinaturaPushGetResponseDto>> findAll(
            @RequestParam(name = "usuarioId", required = false) Long usuarioId,
            Pageable pageable) {
        Page<AssinaturaPush> assinaturasPage = (usuarioId != null)
                ? assinaturaPushService.findByUsuarioId(usuarioId, pageable)
                : assinaturaPushService.findAll(pageable);

        Page<AssinaturaPushGetResponseDto> page = assinaturasPage
                .map(assinatura -> objectMapperUtil.map(assinatura, AssinaturaPushGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca uma assinatura Web Push pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da assinatura push.
     * @return ResponseEntity contendo AssinaturaPushGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AssinaturaPushGetResponseDto> findById(@PathVariable Long id) {
        AssinaturaPush assinatura = assinaturaPushService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(assinatura, AssinaturaPushGetResponseDto.class));
    }

    /**
     * Registra uma nova assinatura Web Push para o usuário autenticado.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados de entrada da assinatura Web Push.
     * @return ResponseEntity contendo a assinatura salva sem chaves sensíveis (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<AssinaturaPushGetResponseDto> save(
            @RequestBody @Valid AssinaturaPushPostRequestDto dto) {
        AssinaturaPush salva = assinaturaPushService.save(objectMapperUtil.map(dto, AssinaturaPush.class));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salva, AssinaturaPushGetResponseDto.class));
    }

    /**
     * Atualiza uma assinatura Web Push existente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Dados atualizados da assinatura Web Push.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(@RequestBody @Valid AssinaturaPushPutRequestDto dto) {
        assinaturaPushService.update(objectMapperUtil.map(dto, AssinaturaPush.class));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove uma assinatura Web Push pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da assinatura push.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        assinaturaPushService.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}

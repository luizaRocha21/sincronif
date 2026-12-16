package br.com.ifba.ia.controller;

import br.com.ifba.ia.dto.EstudoIASalvoGetResponseDto;
import br.com.ifba.ia.dto.EstudoIASalvoPostRequestDto;
import br.com.ifba.ia.entity.EstudoIASalvo;
import br.com.ifba.ia.service.EstudoIASalvoIService;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.infrastructure.security.JwtService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controlador REST para persistência, listagem e exclusão de resumos ancorados e simulados
 * interativos salvos pelo usuário autenticado ({@code /ia/estudos-salvos}, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/ia/estudos-salvos")
@RequiredArgsConstructor
public class EstudoIASalvoController {

    private final EstudoIASalvoIService estudoIASalvoService;
    private final ObjectMapperUtil objectMapperUtil;
    private final JwtService jwtService;

    /**
     * Salva um resumo ancorado ou simulado interativo gerado pela IA vinculado ao usuário
     * autenticado via JWT.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (liberado para ESTUDANTE, MEMBRO_DA, DOCENTE, COORDENACAO e ADMIN autenticados)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param dto Dados do estudo salvo validados com Jakarta Validation.
     * @return ResponseEntity contendo {@link EstudoIASalvoGetResponseDto} persistido (201 Created).
     */
    @PostMapping(
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<EstudoIASalvoGetResponseDto> salvar(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid EstudoIASalvoPostRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        EstudoIASalvo entity = objectMapperUtil.map(dto, EstudoIASalvo.class);
        EstudoIASalvo salvo = estudoIASalvoService.salvar(entity, usuarioAutenticadoId);
        EstudoIASalvoGetResponseDto response = objectMapperUtil.map(salvo, EstudoIASalvoGetResponseDto.class);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Lista os estudos salvos do usuário autenticado ordenados do mais recente para o mais antigo,
     * aceitando filtro opcional por tipo ({@code RESUMO} ou {@code SIMULADO}).
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (isolado por usuarioId autenticado via JWT)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param tipo Filtro opcional pelo tipo de estudo ({@code RESUMO} ou {@code SIMULADO}).
     * @return ResponseEntity contendo lista ordenada de {@link EstudoIASalvoGetResponseDto} (200 OK).
     */
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<EstudoIASalvoGetResponseDto>> listar(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestParam(name = "tipo", required = false) String tipo) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        List<EstudoIASalvo> estudos = estudoIASalvoService.listarPorUsuario(usuarioAutenticadoId, tipo);
        List<EstudoIASalvoGetResponseDto> response = objectMapperUtil.mapAll(
                estudos, EstudoIASalvoGetResponseDto.class);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    /**
     * Exclui um estudo salvo validando que pertence ao usuário autenticado via JWT.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (valida propriedade do registro pelo usuarioId do JWT)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador do estudo salvo a excluir.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/{id}")
    public ResponseEntity<Void> excluir(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable("id") Long id) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        estudoIASalvoService.excluir(id, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    private Long extrairUsuarioAutenticadoId(String authorizationHeader) {
        String token = jwtService.extrairTokenBearer(authorizationHeader);
        return jwtService.validarToken(token).usuarioId();
    }
}

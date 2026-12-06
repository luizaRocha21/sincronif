package br.com.ifba.reposicao.controller;

import br.com.ifba.infrastructure.enums.StatusFluxoAprovacaoEnum;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.infrastructure.security.JwtService;
import br.com.ifba.reposicao.dto.SolicitacaoReposicaoGetResponseDto;
import br.com.ifba.reposicao.dto.SolicitacaoReposicaoPostRequestDto;
import br.com.ifba.reposicao.dto.SolicitacaoReposicaoPutRequestDto;
import br.com.ifba.reposicao.entity.SolicitacaoReposicao;
import br.com.ifba.reposicao.service.SolicitacaoReposicaoIService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador REST para gerenciamento de {@code SolicitacaoReposicao} voltado a opções
 * nível {@code AMARELO} de reposição de aula (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/solicitacoes-reposicao")
@RequiredArgsConstructor
public class SolicitacaoReposicaoController {

    private final SolicitacaoReposicaoIService solicitacaoReposicaoService;
    private final ObjectMapperUtil objectMapperUtil;
    private final JwtService jwtService;

    /**
     * Lista solicitações de reposição de forma paginada, com filtros opcionais.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (paginado conforme padrão PRG04)
     * @param cursoId Identificador opcional do curso.
     * @param ofertaDisciplinaId Identificador opcional da oferta de disciplina.
     * @param docenteSolicitanteId Identificador opcional do docente solicitante.
     * @param status Status opcional do fluxo de aprovação.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de SolicitacaoReposicaoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<SolicitacaoReposicaoGetResponseDto>> findAll(
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            @RequestParam(name = "ofertaDisciplinaId", required = false) Long ofertaDisciplinaId,
            @RequestParam(name = "docenteSolicitanteId", required = false) Long docenteSolicitanteId,
            @RequestParam(name = "status", required = false) StatusFluxoAprovacaoEnum status,
            Pageable pageable) {
        Page<SolicitacaoReposicao> pagina;
        if (ofertaDisciplinaId != null) {
            pagina = solicitacaoReposicaoService.findByOfertaDisciplinaId(ofertaDisciplinaId, pageable);
        } else if (docenteSolicitanteId != null) {
            pagina = solicitacaoReposicaoService.findByDocenteSolicitanteId(docenteSolicitanteId, pageable);
        } else if (status != null) {
            pagina = solicitacaoReposicaoService.findByStatus(status, pageable);
        } else if (cursoId != null) {
            pagina = solicitacaoReposicaoService.findByCursoId(cursoId, pageable);
        } else {
            pagina = solicitacaoReposicaoService.findAll(pageable);
        }

        Page<SolicitacaoReposicaoGetResponseDto> page = pagina
                .map(s -> objectMapperUtil.map(s, SolicitacaoReposicaoGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca uma solicitação de reposição pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da solicitação.
     * @return ResponseEntity contendo SolicitacaoReposicaoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SolicitacaoReposicaoGetResponseDto> findById(@PathVariable Long id) {
        SolicitacaoReposicao solicitacao = solicitacaoReposicaoService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(solicitacao, SolicitacaoReposicaoGetResponseDto.class));
    }

    /**
     * Cadastra uma nova solicitação de reposição para opção nível {@code AMARELO}.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param dto Dados de criação da solicitação de reposição.
     * @return ResponseEntity contendo a solicitação criada (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<SolicitacaoReposicaoGetResponseDto> save(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid SolicitacaoReposicaoPostRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        SolicitacaoReposicao salva = solicitacaoReposicaoService.save(
                objectMapperUtil.map(dto, SolicitacaoReposicao.class),
                usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salva, SolicitacaoReposicaoGetResponseDto.class));
    }

    /**
     * Atualiza uma solicitação de reposição em tramitação.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param dto Dados atualizados da solicitação.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid SolicitacaoReposicaoPutRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        solicitacaoReposicaoService.update(
                objectMapperUtil.map(dto, SolicitacaoReposicao.class),
                usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove uma solicitação de reposição ainda não aprovada pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador único da solicitação.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        solicitacaoReposicaoService.delete(id, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    private Long extrairUsuarioAutenticadoId(String authorizationHeader) {
        String token = jwtService.extrairTokenBearer(authorizationHeader);
        return jwtService.validarToken(token).usuarioId();
    }
}

package br.com.ifba.negociacao.controller;

import br.com.ifba.infrastructure.enums.StatusNegociacaoConflitoEnum;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.infrastructure.security.JwtService;
import br.com.ifba.negociacao.dto.ConcluirNegociacaoRequestDto;
import br.com.ifba.negociacao.dto.ConcluirNegociacaoResponseDto;
import br.com.ifba.negociacao.dto.MensagemNegociacaoGetResponseDto;
import br.com.ifba.negociacao.dto.MensagemNegociacaoPostRequestDto;
import br.com.ifba.negociacao.dto.NegociacaoConflitoGetResponseDto;
import br.com.ifba.negociacao.dto.NegociacaoConflitoPostRequestDto;
import br.com.ifba.negociacao.dto.NegociacaoConflitoPutRequestDto;
import br.com.ifba.negociacao.entity.MensagemNegociacao;
import br.com.ifba.negociacao.entity.NegociacaoConflito;
import br.com.ifba.negociacao.service.ConclusaoNegociacaoResultado;
import br.com.ifba.negociacao.service.NegociacaoConflitoIService;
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
 * Controlador REST para threads contextualizadas de negociação de conflitos
 * ({@code NegociacaoConflito} e {@code MensagemNegociacao}) quando um evento entra em
 * {@code EM_ALINHAMENTO}, com conclusão transacional atualizando status dos eventos
 * (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/negociacoes-conflito")
@RequiredArgsConstructor
public class NegociacaoConflitoController {

    private final NegociacaoConflitoIService negociacaoService;
    private final ObjectMapperUtil objectMapperUtil;
    private final JwtService jwtService;

    /**
     * Lista threads de negociação de conflito de forma paginada, com filtros opcionais.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (paginado conforme padrão PRG04)
     * @param cursoId Identificador opcional do curso.
     * @param eventoPrincipalId Identificador opcional do evento principal.
     * @param status Status opcional da negociação.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de NegociacaoConflitoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<NegociacaoConflitoGetResponseDto>> findAll(
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            @RequestParam(name = "eventoPrincipalId", required = false) Long eventoPrincipalId,
            @RequestParam(name = "status", required = false) StatusNegociacaoConflitoEnum status,
            Pageable pageable) {
        Page<NegociacaoConflito> pagina;
        if (eventoPrincipalId != null) {
            pagina = negociacaoService.findByEventoPrincipalId(eventoPrincipalId, pageable);
        } else if (status != null) {
            pagina = negociacaoService.findByStatus(status, pageable);
        } else if (cursoId != null) {
            pagina = negociacaoService.findByCursoId(cursoId, pageable);
        } else {
            pagina = negociacaoService.findAll(pageable);
        }
        Page<NegociacaoConflitoGetResponseDto> page = pagina
                .map(n -> objectMapperUtil.map(n, NegociacaoConflitoGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca uma negociação de conflito pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único da negociação.
     * @return ResponseEntity contendo NegociacaoConflitoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<NegociacaoConflitoGetResponseDto> findById(@PathVariable Long id) {
        NegociacaoConflito negociacao = negociacaoService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(negociacao, NegociacaoConflitoGetResponseDto.class));
    }

    /**
     * Abre uma nova thread contextualizada de negociação e coloca o evento em {@code EM_ALINHAMENTO}.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param dto Dados de abertura da negociação.
     * @return ResponseEntity contendo a negociação criada (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<NegociacaoConflitoGetResponseDto> save(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid NegociacaoConflitoPostRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        NegociacaoConflito salva = negociacaoService.save(
                objectMapperUtil.map(dto, NegociacaoConflito.class),
                usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salva, NegociacaoConflitoGetResponseDto.class));
    }

    /**
     * Atualiza uma negociação de conflito em aberto.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param dto Dados atualizados da negociação.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid NegociacaoConflitoPutRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        negociacaoService.update(
                objectMapperUtil.map(dto, NegociacaoConflito.class),
                usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove uma negociação de conflito pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador único da negociação.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        negociacaoService.delete(id, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Lista paginadamente as mensagens de uma thread de negociação de conflito.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador único da negociação.
     * @param pageable Parâmetros de paginação.
     * @return ResponseEntity contendo página de MensagemNegociacaoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/{id}/mensagens", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<MensagemNegociacaoGetResponseDto>> listarMensagens(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id,
            Pageable pageable) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        Page<MensagemNegociacaoGetResponseDto> page = negociacaoService
                .listarMensagens(id, pageable, usuarioAutenticadoId)
                .map(m -> objectMapperUtil.map(m, MensagemNegociacaoGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Registra uma nova mensagem ou contraproposta oficial na thread de negociação.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador único da negociação.
     * @param dto Conteúdo da mensagem e data alternativa opcional.
     * @return ResponseEntity contendo MensagemNegociacaoGetResponseDto (201 Created).
     */
    @PostMapping(
            path = "/{id}/mensagens",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<MensagemNegociacaoGetResponseDto> adicionarMensagem(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id,
            @RequestBody @Valid MensagemNegociacaoPostRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        MensagemNegociacao salva = negociacaoService.adicionarMensagem(
                id,
                objectMapperUtil.map(dto, MensagemNegociacao.class),
                usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salva, MensagemNegociacaoGetResponseDto.class));
    }

    /**
     * Conclui transacionalmente a negociação de conflito, atualizando o status (e eventuais datas
     * remarcadas) do evento principal e do evento conflitante na mesma transação.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (conclusão atômica da thread + atualização de EventoAcademico)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador único da negociação.
     * @param dto Decisão final da negociação e novos status dos eventos.
     * @return ResponseEntity contendo ConcluirNegociacaoResponseDto (200 OK).
     */
    @PostMapping(
            path = "/{id}/concluir",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<ConcluirNegociacaoResponseDto> concluir(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id,
            @RequestBody @Valid ConcluirNegociacaoRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        ConclusaoNegociacaoResultado resultado = negociacaoService.concluir(id, dto, usuarioAutenticadoId);

        ConcluirNegociacaoResponseDto response = new ConcluirNegociacaoResponseDto(
                objectMapperUtil.map(resultado.negociacaoAtualizada(), NegociacaoConflitoGetResponseDto.class),
                resultado.eventoPrincipalAtualizado().getId(),
                resultado.eventoPrincipalAtualizado().getStatus(),
                resultado.eventoPrincipalAtualizado().getDataEvento(),
                resultado.eventoConflitanteAtualizado() != null
                        ? resultado.eventoConflitanteAtualizado().getId()
                        : null,
                resultado.eventoConflitanteAtualizado() != null
                        ? resultado.eventoConflitanteAtualizado().getStatus()
                        : null,
                resultado.eventoConflitanteAtualizado() != null
                        ? resultado.eventoConflitanteAtualizado().getDataEvento()
                        : null,
                resultado.mensagemEncerramento() != null
                        ? objectMapperUtil.map(
                                resultado.mensagemEncerramento(), MensagemNegociacaoGetResponseDto.class)
                        : null
        );
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    private Long extrairUsuarioAutenticadoId(String authorizationHeader) {
        String token = jwtService.extrairTokenBearer(authorizationHeader);
        return jwtService.validarToken(token).usuarioId();
    }
}

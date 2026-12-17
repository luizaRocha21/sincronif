package br.com.ifba.negociacao.controller;

import br.com.ifba.infrastructure.enums.StatusNegociacaoConflitoEnum;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.JwtService;
import br.com.ifba.negociacao.dto.AbrirMediacaoDocenteRequestDto;
import br.com.ifba.negociacao.dto.ConcluirNegociacaoRequestDto;
import br.com.ifba.negociacao.dto.ConcluirNegociacaoResponseDto;
import br.com.ifba.negociacao.dto.MensagemNegociacaoGetResponseDto;
import br.com.ifba.negociacao.dto.MensagemNegociacaoPostRequestDto;
import br.com.ifba.negociacao.dto.NegociacaoConflitoGetResponseDto;
import br.com.ifba.negociacao.dto.NegociacaoConflitoPostRequestDto;
import br.com.ifba.negociacao.dto.NegociacaoConflitoPutRequestDto;
import br.com.ifba.negociacao.dto.ResponderMediacaoDocenteRequestDto;
import br.com.ifba.negociacao.entity.NegociacaoConflito;
import br.com.ifba.negociacao.service.ConclusaoNegociacaoResultado;
import br.com.ifba.negociacao.service.MediacaoDocenteIService;
import br.com.ifba.negociacao.service.NegociacaoConflitoIService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controlador REST para threads contextualizadas de negociação de conflitos
 * ({@code NegociacaoConflito} e {@code MensagemNegociacao}), incluindo o fluxo completo
 * de Mediação Professor → Professor (abertura, contrapropostas, aceite/recusa/cancelamento
 * com atualização automática do calendário) (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/negociacoes-conflito")
@RequiredArgsConstructor
public class NegociacaoConflitoController {

    private final NegociacaoConflitoIService negociacaoService;
    private final MediacaoDocenteIService mediacaoDocenteService;
    private final ObjectMapperUtil objectMapperUtil;
    private final JwtService jwtService;

    // ==================== Fluxo Professor → Professor ====================

    /**
     * Lista todas as negociações/mediações em que o docente autenticado é solicitante ou
     * destinatário, enriquecidas com nomes reais, disciplinas, alunos em comum e mensagens.
     */
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<NegociacaoConflitoGetResponseDto>> listarMediacoesDocente(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestParam(name = "status", required = false) String status) {
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        List<NegociacaoConflitoGetResponseDto> lista =
                mediacaoDocenteService.listarMinhasMediacoes(usuarioAutenticadoId, status);
        return ResponseEntity.status(HttpStatus.OK).body(lista);
    }

    /**
     * Abre uma nova negociação de conflito professor → professor direcionada a um colega docente,
     * registrando a mensagem inicial e colocando o evento em alinhamento.
     */
    @PostMapping(
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<NegociacaoConflitoGetResponseDto> abrirMediacaoDocente(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid AbrirMediacaoDocenteRequestDto dto) {
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        NegociacaoConflitoGetResponseDto criada =
                mediacaoDocenteService.abrirMediacao(dto, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.CREATED).body(criada);
    }

    /**
     * Permite ao destinatário (ou contraparte da última contraproposta) ACEITAR ou RECUSAR,
     * ou ao solicitante CANCELAR a negociação. Ao ACEITAR, atualiza automaticamente o
     * {@code EventoAcademico} no calendário e grava mensagem de sistema.
     */
    @PatchMapping(
            path = "/{id}/responder",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<NegociacaoConflitoGetResponseDto> responderMediacao(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id,
            @RequestBody @Valid ResponderMediacaoDocenteRequestDto dto) {
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        NegociacaoConflitoGetResponseDto atualizada =
                mediacaoDocenteService.responderMediacao(id, dto, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.OK).body(atualizada);
    }

    @PostMapping(path = "/{id}/aceitar", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<NegociacaoConflitoGetResponseDto> aceitarMediacao(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id,
            @RequestBody(required = false) ResponderMediacaoDocenteRequestDto dto) {
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        ResponderMediacaoDocenteRequestDto efetivo = dto != null ? dto : new ResponderMediacaoDocenteRequestDto();
        efetivo.setDecisao("ACEITAR");
        return ResponseEntity.status(HttpStatus.OK)
                .body(mediacaoDocenteService.responderMediacao(id, efetivo, usuarioAutenticadoId));
    }

    @PostMapping(path = "/{id}/recusar", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<NegociacaoConflitoGetResponseDto> recusarMediacao(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id,
            @RequestBody(required = false) ResponderMediacaoDocenteRequestDto dto) {
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        ResponderMediacaoDocenteRequestDto efetivo = dto != null ? dto : new ResponderMediacaoDocenteRequestDto();
        efetivo.setDecisao("RECUSAR");
        return ResponseEntity.status(HttpStatus.OK)
                .body(mediacaoDocenteService.responderMediacao(id, efetivo, usuarioAutenticadoId));
    }

    @PostMapping(path = "/{id}/cancelar", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<NegociacaoConflitoGetResponseDto> cancelarMediacao(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id,
            @RequestBody(required = false) ResponderMediacaoDocenteRequestDto dto) {
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        ResponderMediacaoDocenteRequestDto efetivo = dto != null ? dto : new ResponderMediacaoDocenteRequestDto();
        efetivo.setDecisao("CANCELAR");
        return ResponseEntity.status(HttpStatus.OK)
                .body(mediacaoDocenteService.responderMediacao(id, efetivo, usuarioAutenticadoId));
    }

    // ==================== Endpoints Paginados e Legados (Compatibilidade 100%) ====================

    /**
     * Lista threads de negociação de conflito de forma paginada, com filtros opcionais e
     * metadados enriquecidos (nomes reais, disciplinas, alunos em comum e mensagens).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<NegociacaoConflitoGetResponseDto>> findAll(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            @RequestParam(name = "eventoPrincipalId", required = false) Long eventoPrincipalId,
            @RequestParam(name = "status", required = false) StatusNegociacaoConflitoEnum status,
            Pageable pageable) {
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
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
        List<NegociacaoConflitoGetResponseDto> enriquecidos =
                mediacaoDocenteService.enriquecerNegociacoes(pagina.getContent(), usuarioAutenticadoId);
        Page<NegociacaoConflitoGetResponseDto> page =
                new PageImpl<>(enriquecidos, pageable, pagina.getTotalElements());
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca uma negociação de conflito enriquecida pelo identificador único.
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<NegociacaoConflitoGetResponseDto> findById(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id) {
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        return ResponseEntity.status(HttpStatus.OK)
                .body(mediacaoDocenteService.buscarMediacaoEnriquecidaPorId(id, usuarioAutenticadoId));
    }

    /**
     * Abre uma nova thread contextualizada de negociação (rota legada PRG04).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<NegociacaoConflitoGetResponseDto> save(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid NegociacaoConflitoPostRequestDto dto) {
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        NegociacaoConflito salva = negociacaoService.save(
                objectMapperUtil.map(dto, NegociacaoConflito.class),
                usuarioAutenticadoId);
        List<NegociacaoConflitoGetResponseDto> enriquecidos =
                mediacaoDocenteService.enriquecerNegociacoes(List.of(salva), usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.CREATED).body(enriquecidos.get(0));
    }

    /**
     * Atualiza uma negociação de conflito em aberto.
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid NegociacaoConflitoPutRequestDto dto) {
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        negociacaoService.update(
                objectMapperUtil.map(dto, NegociacaoConflito.class),
                usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove uma negociação de conflito pelo identificador único.
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id) {
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        negociacaoService.delete(id, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Lista paginadamente as mensagens enriquecidas (com {@code autorNome} real) de uma thread.
     */
    @GetMapping(path = "/{id}/mensagens", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<MensagemNegociacaoGetResponseDto>> listarMensagens(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id,
            Pageable pageable) {
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        List<MensagemNegociacaoGetResponseDto> todas =
                mediacaoDocenteService.listarMensagensEnriquecidas(id, usuarioAutenticadoId);
        if (pageable == null || pageable.isUnpaged()) {
            return ResponseEntity.status(HttpStatus.OK).body(new PageImpl<>(todas));
        }
        int inicio = (int) Math.min(pageable.getOffset(), todas.size());
        int fim = Math.min(inicio + pageable.getPageSize(), todas.size());
        return ResponseEntity.status(HttpStatus.OK)
                .body(new PageImpl<>(todas.subList(inicio, fim), pageable, todas.size()));
    }

    /**
     * Registra uma nova mensagem ou contraproposta na thread de negociação, atualizando o status
     * para {@code EM_DIALOGO} e retornando a mensagem com {@code autorNome} real.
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
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        MensagemNegociacaoGetResponseDto salva =
                mediacaoDocenteService.adicionarMensagem(id, dto, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.CREATED).body(salva);
    }

    /**
     * Conclui transacionalmente a negociação de conflito (rota legada PRG04).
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
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        ConclusaoNegociacaoResultado resultado = negociacaoService.concluir(id, dto, usuarioAutenticadoId);

        NegociacaoConflitoGetResponseDto negDto = mediacaoDocenteService
                .enriquecerNegociacoes(List.of(resultado.negociacaoAtualizada()), usuarioAutenticadoId)
                .get(0);

        ConcluirNegociacaoResponseDto response = new ConcluirNegociacaoResponseDto(
                negDto,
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

    private Long resolverUsuarioAutenticadoId(String authorizationHeader) {
        Long doContexto = AuthContextHolder.getUsuarioId();
        if (doContexto != null) {
            return doContexto;
        }
        String token = jwtService.extrairTokenBearer(authorizationHeader);
        return jwtService.validarToken(token).usuarioId();
    }
}

package br.com.ifba.reposicao.controller;

import br.com.ifba.infrastructure.enums.StatusFluxoAprovacaoEnum;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.infrastructure.security.JwtService;
import br.com.ifba.reposicao.dto.AceitarAcordoLiberacaoRequestDto;
import br.com.ifba.reposicao.dto.AceitarAcordoLiberacaoResponseDto;
import br.com.ifba.reposicao.dto.AcordoLiberacaoGetResponseDto;
import br.com.ifba.reposicao.dto.AcordoLiberacaoPostRequestDto;
import br.com.ifba.reposicao.dto.AcordoLiberacaoPutRequestDto;
import br.com.ifba.reposicao.dto.SolicitacaoReposicaoGetResponseDto;
import br.com.ifba.reposicao.entity.AcordoLiberacao;
import br.com.ifba.reposicao.service.AceiteAcordoLiberacaoResultado;
import br.com.ifba.reposicao.service.AcordoLiberacaoIService;
import br.com.ifba.sessaoaula.dto.SessaoAulaGetResponseDto;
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
 * Controlador REST para {@code AcordoLiberacao} voltado a opções nível {@code AMARELO},
 * com aceite transacional que cria automaticamente a {@code SessaoAula} do tipo
 * {@code REPOSICAO}, vincula em {@code sessao_gerada_id} e notifica os envolvidos
 * via Web Push (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/acordos-liberacao")
@RequiredArgsConstructor
public class AcordoLiberacaoController {

    private final AcordoLiberacaoIService acordoLiberacaoService;
    private final ObjectMapperUtil objectMapperUtil;
    private final JwtService jwtService;

    /**
     * Lista acordos de liberação de forma paginada, com filtros opcionais.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (paginado conforme padrão PRG04)
     * @param cursoId Identificador opcional do curso.
     * @param sessaoAulaId Identificador opcional da sessão de aula de referência.
     * @param solicitacaoReposicaoId Identificador opcional da solicitação de reposição.
     * @param status Status opcional do fluxo de aprovação.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de AcordoLiberacaoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<AcordoLiberacaoGetResponseDto>> findAll(
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            @RequestParam(name = "sessaoAulaId", required = false) Long sessaoAulaId,
            @RequestParam(name = "solicitacaoReposicaoId", required = false) Long solicitacaoReposicaoId,
            @RequestParam(name = "status", required = false) StatusFluxoAprovacaoEnum status,
            Pageable pageable) {
        Page<AcordoLiberacao> pagina;
        if (solicitacaoReposicaoId != null) {
            pagina = acordoLiberacaoService.findBySolicitacaoReposicaoId(solicitacaoReposicaoId, pageable);
        } else if (sessaoAulaId != null) {
            pagina = acordoLiberacaoService.findBySessaoAulaId(sessaoAulaId, pageable);
        } else if (status != null) {
            pagina = acordoLiberacaoService.findByStatus(status, pageable);
        } else if (cursoId != null) {
            pagina = acordoLiberacaoService.findByCursoId(cursoId, pageable);
        } else {
            pagina = acordoLiberacaoService.findAll(pageable);
        }

        Page<AcordoLiberacaoGetResponseDto> page = pagina
                .map(a -> objectMapperUtil.map(a, AcordoLiberacaoGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca um acordo de liberação pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do acordo.
     * @return ResponseEntity contendo AcordoLiberacaoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AcordoLiberacaoGetResponseDto> findById(@PathVariable Long id) {
        AcordoLiberacao acordo = acordoLiberacaoService.findById(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(acordo, AcordoLiberacaoGetResponseDto.class));
    }

    /**
     * Cadastra um novo acordo de liberação para opção nível {@code AMARELO}.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param dto Dados de criação do acordo de liberação.
     * @return ResponseEntity contendo o acordo criado (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<AcordoLiberacaoGetResponseDto> save(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid AcordoLiberacaoPostRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        AcordoLiberacao salvo = acordoLiberacaoService.save(
                objectMapperUtil.map(dto, AcordoLiberacao.class),
                usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salvo, AcordoLiberacaoGetResponseDto.class));
    }

    /**
     * Atualiza um acordo de liberação em tramitação.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param dto Dados atualizados do acordo.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid AcordoLiberacaoPutRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        acordoLiberacaoService.update(
                objectMapperUtil.map(dto, AcordoLiberacao.class),
                usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove um acordo de liberação ainda não aceito pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador único do acordo.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        acordoLiberacaoService.delete(id, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Aceita transacionalmente um acordo de liberação nível {@code AMARELO}, criando
     * automaticamente a {@code SessaoAula} do tipo {@code REPOSICAO}, vinculando-a em
     * {@code sessao_gerada_id} e disparando notificações Web Push aos envolvidos.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (aceite atômico com geração de SessaoAula REPOSICAO e push)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador único do acordo de liberação.
     * @param dto Metadados opcionais para a sessão de reposição gerada.
     * @return ResponseEntity contendo AceitarAcordoLiberacaoResponseDto (200 OK).
     */
    @PostMapping(
            path = "/{id}/aceitar",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<AceitarAcordoLiberacaoResponseDto> aceitar(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id,
            @RequestBody(required = false) @Valid AceitarAcordoLiberacaoRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        AceiteAcordoLiberacaoResultado resultado =
                acordoLiberacaoService.aceitarAcordo(id, dto, usuarioAutenticadoId);

        AceitarAcordoLiberacaoResponseDto response = new AceitarAcordoLiberacaoResponseDto(
                objectMapperUtil.map(resultado.acordoAtualizado(), AcordoLiberacaoGetResponseDto.class),
                resultado.solicitacaoAtualizada() != null
                        ? objectMapperUtil.map(
                                resultado.solicitacaoAtualizada(),
                                SolicitacaoReposicaoGetResponseDto.class)
                        : null,
                objectMapperUtil.map(resultado.sessaoGerada(), SessaoAulaGetResponseDto.class),
                resultado.usuariosNotificadosIds().size(),
                resultado.totalPushEnviados(),
                resultado.usuariosNotificadosIds()
        );
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    private Long extrairUsuarioAutenticadoId(String authorizationHeader) {
        String token = jwtService.extrairTokenBearer(authorizationHeader);
        return jwtService.validarToken(token).usuarioId();
    }
}

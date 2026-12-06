package br.com.ifba.pessoal.controller;

import br.com.ifba.infrastructure.enums.CategoriaEventoPessoalEnum;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.infrastructure.security.JwtService;
import br.com.ifba.pessoal.dto.EventoPessoalGetResponseDto;
import br.com.ifba.pessoal.dto.EventoPessoalPostRequestDto;
import br.com.ifba.pessoal.dto.EventoPessoalPutRequestDto;
import br.com.ifba.pessoal.dto.GerarMarcosTccRequestDto;
import br.com.ifba.pessoal.dto.MarcosTccGeradosResponseDto;
import br.com.ifba.pessoal.dto.ProgressoComplementarResponseDto;
import br.com.ifba.pessoal.entity.EventoPessoal;
import br.com.ifba.pessoal.service.EventoPessoalIService;
import br.com.ifba.pessoal.service.MarcosTccGeradosResultado;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.util.List;

/**
 * Controlador REST para a Camada 4 ({@link EventoPessoal}), com isolamento estrito
 * por usuário autenticado via JWT, geração automática de marcos de TCC e consulta de
 * progresso de Estágio (200h) e Atividades Complementares (100h) (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/eventos-pessoais")
@RequiredArgsConstructor
public class EventoPessoalController {

    private final EventoPessoalIService eventoPessoalService;
    private final ObjectMapperUtil objectMapperUtil;
    private final JwtService jwtService;

    /**
     * Lista paginada dos eventos pessoais da Camada 4 pertencentes exclusivamente ao
     * usuário autenticado, com filtros opcionais por categoria e intervalo de datas.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (isolado por usuário via JWT)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param categoria Filtro opcional por categoria de evento pessoal.
     * @param dataInicio Data inicial opcional (ISO YYYY-MM-DD).
     * @param dataFim Data final opcional (ISO YYYY-MM-DD).
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo Page de EventoPessoalGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<EventoPessoalGetResponseDto>> findAll(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestParam(name = "categoria", required = false) CategoriaEventoPessoalEnum categoria,
            @RequestParam(name = "dataInicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(name = "dataFim", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            Pageable pageable) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        Page<EventoPessoalGetResponseDto> page = eventoPessoalService
                .findAllByUsuario(usuarioAutenticadoId, categoria, dataInicio, dataFim, pageable)
                .map(evento -> objectMapperUtil.map(evento, EventoPessoalGetResponseDto.class));
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca um evento pessoal pelo identificador garantindo que pertença ao usuário autenticado.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (isolado por usuário via JWT)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador do evento pessoal.
     * @return ResponseEntity contendo EventoPessoalGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EventoPessoalGetResponseDto> findById(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable("id") Long id) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        EventoPessoal encontrado = eventoPessoalService.findByIdAndUsuario(id, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.OK)
                .body(objectMapperUtil.map(encontrado, EventoPessoalGetResponseDto.class));
    }

    /**
     * Cadastra um novo evento pessoal na Camada 4 do usuário autenticado.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (isolado por usuário via JWT)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param dto Dados do evento pessoal a cadastrar.
     * @return ResponseEntity contendo EventoPessoalGetResponseDto criado (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<EventoPessoalGetResponseDto> save(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid EventoPessoalPostRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        EventoPessoal entidade = objectMapperUtil.map(dto, EventoPessoal.class);
        EventoPessoal salvo = eventoPessoalService.save(entidade, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salvo, EventoPessoalGetResponseDto.class));
    }

    /**
     * Atualiza um evento pessoal existente do usuário autenticado (incluindo blocos
     * editáveis do plano de estudos semanal gerado pela IA e marcos de TCC).
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (isolado por usuário via JWT)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param dto Dados atualizados do evento pessoal.
     * @return ResponseEntity sem conteúdo (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid EventoPessoalPutRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        EventoPessoal entidade = objectMapperUtil.map(dto, EventoPessoal.class);
        eventoPessoalService.update(entidade, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Remove um evento pessoal pertencente exclusivamente ao usuário autenticado.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (isolado por usuário via JWT)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador do evento pessoal.
     * @return ResponseEntity sem conteúdo (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable("id") Long id) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        eventoPessoalService.delete(id, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Gera na Camada 4 do usuário autenticado os 4 marcos institucionais de TCC para um
     * período letivo: Carta de Aceite (+15d), Plano de Trabalho (+30d), Versão Preliminar
     * (-15d da defesa) e Entrega Final.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (idempotente por usuário e período letivo via JWT)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param periodoLetivoId Identificador do período letivo de referência.
     * @param request Parâmetros opcionais (data prevista da defesa, entrega final, título, orientador).
     * @return ResponseEntity contendo MarcosTccGeradosResponseDto (201 Created).
     */
    @PostMapping(
            path = "/gerar-marcos-tcc/{periodoLetivoId}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<MarcosTccGeradosResponseDto> gerarMarcosTcc(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable("periodoLetivoId") Long periodoLetivoId,
            @RequestBody(required = false) @Valid GerarMarcosTccRequestDto request) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        MarcosTccGeradosResultado resultado = eventoPessoalService.gerarMarcosTcc(
                periodoLetivoId, request, usuarioAutenticadoId);

        List<EventoPessoalGetResponseDto> marcosDtos = objectMapperUtil.mapAll(
                resultado.marcos(), EventoPessoalGetResponseDto.class);

        MarcosTccGeradosResponseDto response = new MarcosTccGeradosResponseDto(
                resultado.periodoLetivoId(),
                resultado.periodoLetivoCodigo(),
                resultado.dataInicioPeriodo(),
                resultado.dataFimPeriodo(),
                resultado.dataDefesaReferencia(),
                resultado.totalCriados(),
                resultado.totalAtualizados(),
                resultado.totalMantidos(),
                marcosDtos
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Calcula o progresso consolidado de horas de Estágio Supervisionado (meta padrão 200h)
     * e Atividades Complementares (meta padrão 100h) com base nos registros da Camada 4 do
     * usuário autenticado.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (isolado por usuário via JWT)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @return ResponseEntity contendo ProgressoComplementarResponseDto (200 OK).
     */
    @GetMapping(path = "/progresso-complementar", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProgressoComplementarResponseDto> obterProgressoComplementar(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        ProgressoComplementarResponseDto response = eventoPessoalService
                .obterProgressoComplementar(usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    private Long extrairUsuarioAutenticadoId(String authorizationHeader) {
        String token = jwtService.extrairTokenBearer(authorizationHeader);
        return jwtService.validarToken(token).usuarioId();
    }
}

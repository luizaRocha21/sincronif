package br.com.ifba.pessoal.controller;

import br.com.ifba.classroom.entity.ClassroomAtividade;
import br.com.ifba.client.GoogleClassroomWebClient;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.JwtService;
import br.com.ifba.pessoal.dto.EventoPessoalAtualizarPorIdRequestDto;
import br.com.ifba.pessoal.dto.EventoPessoalConcluidoPatchRequestDto;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Controlador REST para a Camada 4 ({@link EventoPessoal}), com isolamento estrito
 * por usuário autenticado via JWT, integração automática das atividades sincronizadas
 * do Google Classroom com data de entrega, geração automática de marcos de TCC e consulta
 * de progresso de Estágio (200h) e Atividades Complementares (100h) (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/eventos-pessoais")
@RequiredArgsConstructor
public class EventoPessoalController {

    private static final String ORIGEM_PESSOAL = "PESSOAL";
    private static final String ROTULO_ORIGEM_PESSOAL = "Agenda Pessoal";
    private static final String ORIGEM_CLASSROOM = "CLASSROOM";
    private static final String ROTULO_ORIGEM_CLASSROOM = "Atividade Classroom";
    private static final int ANO_MINIMO = 2000;
    private static final int ANO_MAXIMO = 2100;

    private final EventoPessoalIService eventoPessoalService;
    private final ObjectMapperUtil objectMapperUtil;
    private final JwtService jwtService;

    /**
     * Lista paginada dos compromissos pessoais da Camada 4 integrados às atividades
     * sincronizadas do Google Classroom (que possuam {@code data_entrega} no período
     * consultado) pertencentes exclusivamente ao usuário autenticado.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (isolado por usuário via JWT; suporta filtro por categoria, dataInicio/dataFim, ano/mes ou data)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param categoria Filtro opcional por categoria (incluindo {@code CLASSROOM}).
     * @param dataInicio Data inicial opcional (ISO YYYY-MM-DD).
     * @param dataFim Data final opcional (ISO YYYY-MM-DD).
     * @param ano Ano opcional para consulta mensal (usado em conjunto com {@code mes}).
     * @param mes Mês opcional (1..12) para consulta mensal (usado em conjunto com {@code ano}).
     * @param data Data única opcional (ISO YYYY-MM-DD) para resumo diário.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo Page de EventoPessoalGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<EventoPessoalGetResponseDto>> findAll(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestParam(name = "categoria", required = false) String categoria,
            @RequestParam(name = "dataInicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(name = "dataFim", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(name = "ano", required = false) Integer ano,
            @RequestParam(name = "mes", required = false) Integer mes,
            @RequestParam(name = "data", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            Pageable pageable) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        LocalDate[] intervalo = resolverIntervaloConsulta(dataInicio, dataFim, ano, mes, data);

        Page<EventoPessoalGetResponseDto> page = eventoPessoalService
                .consultarAgendaIntegrada(usuarioAutenticadoId, categoria, intervalo[0], intervalo[1], pageable)
                .map(this::mapearItemIntegradoParaDto);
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
                .body(mapearEventoPessoalParaDto(encontrado));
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
                .body(mapearEventoPessoalParaDto(salvo));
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
     * Atualiza um evento pessoal existente informando o identificador diretamente na rota,
     * aceitando horários opcionais vazios ou nulos sem erro de JSON malformado.
     *
     * @author Equipe SincronIF
     * @apiNote Rota RESTful complementar isolada por usuário autenticado via JWT.
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador do evento pessoal.
     * @param dto Dados atualizados do evento pessoal.
     * @return ResponseEntity sem conteúdo (204 No Content).
     */
    @PutMapping(
            path = "/{id}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> updatePorId(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable("id") Long id,
            @RequestBody @Valid EventoPessoalAtualizarPorIdRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        EventoPessoal entidade = objectMapperUtil.map(dto, EventoPessoal.class);
        entidade.setId(id);
        eventoPessoalService.update(entidade, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Alterna o indicador {@code concluido} de qualquer evento pessoal pertencente ao usuário
     * autenticado — incluindo Marcos de TCC e eventos com {@code editavel = false} ou
     * {@code geradoPorIa = true}.
     *
     * @author Equipe SincronIF
     * @apiNote Endpoint dedicado PATCH validando apenas a titularidade do evento via JWT.
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador do evento pessoal.
     * @param dto Payload simples contendo {@code concluido} (true/false).
     * @return ResponseEntity contendo EventoPessoalGetResponseDto atualizado (200 OK).
     */
    @PatchMapping(
            path = "/{id}/concluido",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<EventoPessoalGetResponseDto> alterarConcluido(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable("id") Long id,
            @RequestBody @Valid EventoPessoalConcluidoPatchRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        EventoPessoal atualizado = eventoPessoalService.alterarConcluido(
                id, dto.getConcluido(), usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.OK).body(mapearEventoPessoalParaDto(atualizado));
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

        List<EventoPessoalGetResponseDto> marcosDtos = resultado.marcos().stream()
                .map(this::mapearEventoPessoalParaDto)
                .toList();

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

    private LocalDate[] resolverIntervaloConsulta(
            LocalDate dataInicio,
            LocalDate dataFim,
            Integer ano,
            Integer mes,
            LocalDate data) {
        if (data != null) {
            return new LocalDate[]{data, data};
        }
        if (ano != null || mes != null) {
            if (ano == null || mes == null) {
                throw new BusinessException("Informe ano e mes em conjunto para consultar a agenda mensal.");
            }
            if (ano < ANO_MINIMO || ano > ANO_MAXIMO) {
                throw new BusinessException("O parâmetro 'ano' deve estar entre 2000 e 2100.");
            }
            if (mes < 1 || mes > 12) {
                throw new BusinessException("O parâmetro 'mes' deve estar entre 1 e 12.");
            }
            YearMonth competencia = YearMonth.of(ano, mes);
            return new LocalDate[]{competencia.atDay(1), competencia.atEndOfMonth()};
        }
        return new LocalDate[]{dataInicio, dataFim};
    }

    private EventoPessoalGetResponseDto mapearItemIntegradoParaDto(
            EventoPessoalIService.ItemAgendaPessoalIntegrada item) {
        if (!item.ehClassroom()) {
            return mapearEventoPessoalParaDto(item.eventoPessoal());
        }
        return mapearAtividadeClassroomParaDto(item);
    }

    private EventoPessoalGetResponseDto mapearEventoPessoalParaDto(EventoPessoal evento) {
        EventoPessoalGetResponseDto dto = objectMapperUtil.map(evento, EventoPessoalGetResponseDto.class);
        dto.setCategoria(evento.getCategoria() != null ? evento.getCategoria().name() : null);
        dto.setOrigem(ORIGEM_PESSOAL);
        dto.setOrigemRotulo(ROTULO_ORIGEM_PESSOAL);
        dto.setMateriaNome(null);
        dto.setStatusEntrega(null);
        dto.setLinkClassroom(null);
        return dto;
    }

    private EventoPessoalGetResponseDto mapearAtividadeClassroomParaDto(
            EventoPessoalIService.ItemAgendaPessoalIntegrada item) {
        ClassroomAtividade atividade = item.atividadeClassroom();
        EventoPessoalGetResponseDto dto = new EventoPessoalGetResponseDto();
        dto.setId(atividade.getId() != null ? -atividade.getId() : null);
        dto.setUsuarioId(atividade.getUsuarioId());
        dto.setCategoria(ORIGEM_CLASSROOM);
        dto.setOrigem(ORIGEM_CLASSROOM);
        dto.setOrigemRotulo(ROTULO_ORIGEM_CLASSROOM);
        dto.setMateriaNome(item.materiaNome());
        dto.setStatusEntrega(atividade.getStatusEntrega());
        dto.setLinkClassroom(atividade.getLinkClassroom());
        dto.setTitulo(atividade.getTitulo());
        dto.setDescricao(atividade.getDescricao());
        dto.setDataEvento(item.dataReferencia());
        dto.setHoraInicio(item.horaReferencia());
        dto.setGeradoPorIa(Boolean.FALSE);
        dto.setEditavel(Boolean.FALSE);
        dto.setConcluido(GoogleClassroomWebClient.STATUS_ENTREGUE.equalsIgnoreCase(atividade.getStatusEntrega()));
        dto.setCriadoEm(atividade.getAtualizadoEm());
        dto.setAtualizadoEm(atividade.getAtualizadoEm());
        return dto;
    }

    private Long extrairUsuarioAutenticadoId(String authorizationHeader) {
        Long usuarioContexto = AuthContextHolder.getUsuarioId();
        if (usuarioContexto != null) {
            return usuarioContexto;
        }
        String token = jwtService.extrairTokenBearer(authorizationHeader);
        return jwtService.validarToken(token).usuarioId();
    }
}

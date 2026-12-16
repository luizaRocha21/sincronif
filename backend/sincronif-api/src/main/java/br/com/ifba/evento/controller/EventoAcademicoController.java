package br.com.ifba.evento.controller;

import br.com.ifba.docente.service.DocenteImpactoEnriquecimentoIService;
import br.com.ifba.evento.dto.DocenteNotificadoExtensaoDto;
import br.com.ifba.evento.dto.EstenderProvaRequestDto;
import br.com.ifba.evento.dto.EstenderProvaResponseDto;
import br.com.ifba.evento.dto.EventoAcademicoGetResponseDto;
import br.com.ifba.evento.dto.EventoAcademicoPostRequestDto;
import br.com.ifba.evento.dto.EventoAcademicoPutRequestDto;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.service.DocenteNotificadoExtensaoResultado;
import br.com.ifba.evento.service.EventoAcademicoIService;
import br.com.ifba.evento.service.ExtensaoProvaResultado;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.JwtService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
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
 * Controlador REST para gerenciamento de eventos acadêmicos nas Camadas 1 (GERAL_CAMPUS),
 * 2B (GERAL_CURSO com propagação automática de provas/impacto) e 3 (DISCIPLINA), com soft delete
 * e extensão de prova (+20/+30 min) notificando docentes do horário seguinte via Web Push
 * (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/eventos-academicos")
@RequiredArgsConstructor
public class EventoAcademicoController {

    private final EventoAcademicoIService eventoAcademicoService;
    private final DocenteImpactoEnriquecimentoIService docenteImpactoEnriquecimentoService;
    private final ObjectMapperUtil objectMapperUtil;
    private final JwtService jwtService;

    /**
     * Lista eventos acadêmicos ativos (não excluídos) de forma paginada, com filtros opcionais.
     * Quando {@code camada=GERAL_CURSO} é informado, provas presenciais e eventos da Camada 3
     * com {@code impactaOutrosHorarios=true} são propagados automaticamente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (filtra automaticamente excluidoEm IS NULL e propaga Camada 2B)
     * @param camada Camada opcional (GERAL_CAMPUS, GERAL_CURSO ou DISCIPLINA).
     * @param cursoId Identificador opcional do curso.
     * @param ofertaDisciplinaId Identificador opcional da oferta de disciplina.
     * @param dataInicio Data inicial opcional (ISO yyyy-MM-dd), aplicada em consultas da Camada 2B.
     * @param dataFim Data final opcional (ISO yyyy-MM-dd), aplicada em consultas da Camada 2B.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de EventoAcademicoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findall", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<EventoAcademicoGetResponseDto>> findAll(
            @RequestParam(name = "camada", required = false) CamadaEventoEnum camada,
            @RequestParam(name = "cursoId", required = false) Long cursoId,
            @RequestParam(name = "ofertaDisciplinaId", required = false) Long ofertaDisciplinaId,
            @RequestParam(name = "dataInicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(name = "dataFim", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            Pageable pageable) {
        Page<EventoAcademico> eventosPage;
        if (camada == CamadaEventoEnum.GERAL_CURSO) {
            eventosPage = eventoAcademicoService.findCamada2B(cursoId, dataInicio, dataFim, pageable);
        } else if (ofertaDisciplinaId != null) {
            eventosPage = eventoAcademicoService.findByOfertaDisciplinaId(ofertaDisciplinaId, pageable);
        } else if (cursoId != null && camada != null) {
            eventosPage = eventoAcademicoService.findByCursoIdAndCamada(cursoId, camada, pageable);
        } else if (camada != null) {
            eventosPage = eventoAcademicoService.findByCamada(camada, pageable);
        } else if (cursoId != null) {
            eventosPage = eventoAcademicoService.findByCursoId(cursoId, pageable);
        } else {
            eventosPage = eventoAcademicoService.findAll(pageable);
        }

        java.util.Set<Long> ofertasDocenteIds = eventoAcademicoService.resolverOfertasDoDocenteAutenticado();
        Long usuarioId = AuthContextHolder.getUsuarioId();
        Page<EventoAcademicoGetResponseDto> page = mapAndEnrichPage(eventosPage, usuarioId, ofertasDocenteIds);
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Consulta os eventos da Camada 2B (GERAL_CURSO) de um curso específico, propagando
     * automaticamente provas presenciais e eventos da Camada 3 com {@code impactaOutrosHorarios=true}.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (consulta dedicada da Camada 2B com propagação automática)
     * @param cursoId Identificador único do curso.
     * @param dataInicio Data inicial opcional (ISO yyyy-MM-dd).
     * @param dataFim Data final opcional (ISO yyyy-MM-dd).
     * @param pageable Parâmetros de paginação e ordenação.
     * @return ResponseEntity contendo página de EventoAcademicoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/camada-2b/{cursoId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<EventoAcademicoGetResponseDto>> findCamada2BByCurso(
            @PathVariable Long cursoId,
            @RequestParam(name = "dataInicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(name = "dataFim", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            Pageable pageable) {
        java.util.Set<Long> ofertasDocenteIds = eventoAcademicoService.resolverOfertasDoDocenteAutenticado();
        Long usuarioId = AuthContextHolder.getUsuarioId();
        Page<EventoAcademico> eventosPage = eventoAcademicoService.findCamada2B(
                cursoId, dataInicio, dataFim, pageable);
        Page<EventoAcademicoGetResponseDto> page = mapAndEnrichPage(eventosPage, usuarioId, ofertasDocenteIds);
        return ResponseEntity.status(HttpStatus.OK).body(page);
    }

    /**
     * Busca um evento acadêmico ativo pelo identificador único.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param id Identificador único do evento acadêmico.
     * @return ResponseEntity contendo EventoAcademicoGetResponseDto (200 OK).
     */
    @GetMapping(path = "/findbyid/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EventoAcademicoGetResponseDto> findById(@PathVariable Long id) {
        EventoAcademico evento = eventoAcademicoService.findById(id);
        return ResponseEntity.status(HttpStatus.OK).body(toGetResponseDto(evento));
    }

    /**
     * Cadastra um novo evento acadêmico validando permissão de escrita por camada e escopo via JWT.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (RBAC por camada: estudante bloqueado, MandatoDA apenas Camada 2B estudantil)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param dto Dados de entrada do evento acadêmico.
     * @return ResponseEntity contendo o evento salvo em DTO (201 Created).
     */
    @PostMapping(
            path = "/save",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<EventoAcademicoGetResponseDto> save(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid EventoAcademicoPostRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        EventoAcademico salvo = eventoAcademicoService.save(
                objectMapperUtil.map(dto, EventoAcademico.class),
                usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.CREATED).body(toGetResponseDto(salvo));
    }

    /**
     * Atualiza um evento acadêmico ativo existente validando permissão de escrita via JWT.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param dto Dados atualizados do evento acadêmico.
     * @return ResponseEntity vazio (204 No Content).
     */
    @PutMapping(
            path = "/update",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> update(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid EventoAcademicoPutRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        eventoAcademicoService.update(
                objectMapperUtil.map(dto, EventoAcademico.class),
                usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Realiza exclusão lógica (soft delete via {@code excluidoEm}) em um evento acadêmico.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador único do evento acadêmico.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/delete/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> delete(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        eventoAcademicoService.delete(id, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Estende uma prova presencial em +20 ou +30 minutos e notifica via WebPushWebClient
     * os docentes do horário seguinte que possuam estudantes em comum com a prova.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (notificações Web Push agregadas sem PII em conformidade com LGPD)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param id Identificador único do evento de prova presencial.
     * @param dto Quantidade de minutos de extensão (20 ou 30) e justificativa opcional.
     * @return ResponseEntity contendo EstenderProvaResponseDto (200 OK).
     */
    @PostMapping(
            path = "/{id}/estender-prova",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<EstenderProvaResponseDto> estenderProva(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long id,
            @RequestBody @Valid EstenderProvaRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        ExtensaoProvaResultado resultado = eventoAcademicoService.estenderProva(
                id,
                dto.getMinutosExtensao(),
                dto.getJustificativa(),
                usuarioAutenticadoId
        );

        List<DocenteNotificadoExtensaoDto> docentesDto = resultado.docentesNotificados().stream()
                .map(this::toDocenteNotificadoDto)
                .toList();

        EstenderProvaResponseDto response = new EstenderProvaResponseDto(
                toGetResponseDto(resultado.eventoAtualizado()),
                resultado.minutosAdicionados(),
                resultado.minutosExtensaoTotal(),
                resultado.faixaHorarioSeguinteCodigo(),
                resultado.totalDocentesNotificados(),
                resultado.totalNotificacoesPushEnviadas(),
                docentesDto
        );
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    private Long extrairUsuarioAutenticadoId(String authorizationHeader) {
        String token = jwtService.extrairTokenBearer(authorizationHeader);
        return jwtService.validarToken(token).usuarioId();
    }

    private Page<EventoAcademicoGetResponseDto> mapAndEnrichPage(
            Page<EventoAcademico> eventosPage,
            Long usuarioAutenticadoId,
            java.util.Set<Long> ofertasDocenteIds) {
        List<EventoAcademico> content = eventosPage.getContent();
        List<EventoAcademicoGetResponseDto> dtos = content.stream()
                .map(evento -> toGetResponseDto(evento, usuarioAutenticadoId, ofertasDocenteIds))
                .toList();
        docenteImpactoEnriquecimentoService.enriquecerEventosDto(
                content, dtos, usuarioAutenticadoId, ofertasDocenteIds);
        return new PageImpl<>(dtos, eventosPage.getPageable(), eventosPage.getTotalElements());
    }

    private EventoAcademicoGetResponseDto toGetResponseDto(EventoAcademico evento) {
        java.util.Set<Long> ofertasDocenteIds = eventoAcademicoService.resolverOfertasDoDocenteAutenticado();
        Long usuarioId = AuthContextHolder.getUsuarioId();
        EventoAcademicoGetResponseDto dto = toGetResponseDto(evento, usuarioId, ofertasDocenteIds);
        docenteImpactoEnriquecimentoService.enriquecerEventosDto(
                List.of(evento), List.of(dto), usuarioId, ofertasDocenteIds);
        return dto;
    }

    private EventoAcademicoGetResponseDto toGetResponseDto(
            EventoAcademico evento, Long usuarioAutenticadoId, java.util.Set<Long> ofertasDocenteIds) {
        EventoAcademicoGetResponseDto dto = objectMapperUtil.map(evento, EventoAcademicoGetResponseDto.class);
        dto.setPropagadoCamada2b(evento.propagaParaCamada2B());
        boolean minhaDisciplina = (evento.getOfertaDisciplinaId() != null
                && ofertasDocenteIds != null
                && ofertasDocenteIds.contains(evento.getOfertaDisciplinaId()))
                || (usuarioAutenticadoId != null
                && usuarioAutenticadoId.equals(evento.getCriadoPorUsuarioId()));
        dto.setEhMinhaDisciplina(minhaDisciplina);
        return dto;
    }

    private DocenteNotificadoExtensaoDto toDocenteNotificadoDto(DocenteNotificadoExtensaoResultado item) {
        return new DocenteNotificadoExtensaoDto(
                item.perfilDocenteId(),
                item.usuarioDocenteId(),
                item.sessaoAulaSeguinteId(),
                item.ofertaDisciplinaSeguinteId(),
                item.faixaHorarioSeguinteCodigo(),
                item.qtdAlunosEmComum(),
                item.notificacaoPushEnviada()
        );
    }
}

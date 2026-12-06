package br.com.ifba.classroom.controller;

import br.com.ifba.classroom.dto.SyncClassroomExtensaoRequestDto;
import br.com.ifba.classroom.dto.SyncClassroomOAuthRequestDto;
import br.com.ifba.classroom.dto.SyncClassroomResponseDto;
import br.com.ifba.classroom.service.SyncClassroomIService;
import br.com.ifba.classroom.service.SyncClassroomResultado;
import br.com.ifba.client.ClassroomCourseDto;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.infrastructure.security.JwtService;
import br.com.ifba.material.dto.MaterialClassroomGetResponseDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controlador REST para integração e sincronização com o Google Classroom via API OAuth
 * ({@code ClassroomWebClient}) e via extensão do navegador ({@code POST /classroom/extensao/sincronizar}),
 * garantindo deduplicação por {@code (oferta_disciplina_id, external_activity_id)} e indexação única
 * de embeddings por oferta de disciplina (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/classroom")
@RequiredArgsConstructor
public class ClassroomController {

    private static final String HEADER_GOOGLE_ACCESS_TOKEN = "X-Google-Access-Token";

    private final SyncClassroomIService syncClassroomService;
    private final ObjectMapperUtil objectMapperUtil;
    private final JwtService jwtService;

    /**
     * Lista as turmas do Google Classroom visíveis para o usuário autenticado via token OAuth Google.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (requer JWT SincronIF e cabeçalho X-Google-Access-Token)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer (JWT SincronIF).
     * @param googleAccessToken Token OAuth 2.0 do Google Classroom informado no cabeçalho X-Google-Access-Token.
     * @param courseStates Filtro opcional de estado das turmas (ex.: ACTIVE).
     * @param pageSize Tamanho máximo da página (1 a 100).
     * @return ResponseEntity contendo lista de ClassroomCourseDto (200 OK).
     */
    @GetMapping(path = "/cursos", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<ClassroomCourseDto>> listarCursosOAuth(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestHeader(name = HEADER_GOOGLE_ACCESS_TOKEN, required = false) String googleAccessToken,
            @RequestParam(name = "courseStates", required = false, defaultValue = "ACTIVE") String courseStates,
            @RequestParam(name = "pageSize", required = false, defaultValue = "50") Integer pageSize) {
        extrairUsuarioAutenticadoId(authorizationHeader);
        List<ClassroomCourseDto> cursos = syncClassroomService
                .listarCursosOAuth(googleAccessToken, courseStates, pageSize);
        return ResponseEntity.status(HttpStatus.OK).body(cursos);
    }

    /**
     * Sincroniza atividades, avisos e materiais de uma oferta de disciplina diretamente da
     * Google Classroom API utilizando o token OAuth do usuário, deduplicando por
     * {@code (oferta_disciplina_id, external_activity_id)} e indexando embeddings uma única vez por oferta.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (requer JWT SincronIF com acesso ao curso da oferta e X-Google-Access-Token)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer (JWT SincronIF).
     * @param googleAccessToken Token OAuth 2.0 do Google Classroom no cabeçalho X-Google-Access-Token.
     * @param dto Parâmetros da oferta de disciplina e turma do Classroom.
     * @return ResponseEntity contendo SyncClassroomResponseDto consolidado (200 OK).
     */
    @PostMapping(
            path = "/sincronizar-oauth",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<SyncClassroomResponseDto> sincronizarViaOAuth(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestHeader(name = HEADER_GOOGLE_ACCESS_TOKEN, required = false) String googleAccessToken,
            @RequestBody @Valid SyncClassroomOAuthRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        SyncClassroomResultado resultado = syncClassroomService.sincronizarViaOAuth(
                dto, googleAccessToken, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.OK).body(toResponseDto(resultado));
    }

    /**
     * Recebe payload coletado pela extensão do navegador no Google Classroom, deduplica todos os itens
     * por {@code (oferta_disciplina_id, external_activity_id)} e indexa embeddings vetoriais (768d)
     * uma única vez por oferta de disciplina.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (requer JWT SincronIF com acesso ao curso da oferta)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer (JWT SincronIF).
     * @param dto Payload validado contendo oferta_disciplina_id ou classroom_course_id e itens coletados.
     * @return ResponseEntity contendo SyncClassroomResponseDto consolidado (200 OK).
     */
    @PostMapping(
            path = "/extensao/sincronizar",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<SyncClassroomResponseDto> sincronizarViaExtensao(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid SyncClassroomExtensaoRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        SyncClassroomResultado resultado = syncClassroomService.sincronizarViaExtensao(
                dto, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.OK).body(toResponseDto(resultado));
    }

    private Long extrairUsuarioAutenticadoId(String authorizationHeader) {
        String token = jwtService.extrairTokenBearer(authorizationHeader);
        return jwtService.validarToken(token).usuarioId();
    }

    private SyncClassroomResponseDto toResponseDto(SyncClassroomResultado resultado) {
        List<MaterialClassroomGetResponseDto> materiaisDto = objectMapperUtil.mapAll(
                resultado.materiais(), MaterialClassroomGetResponseDto.class);
        return new SyncClassroomResponseDto(
                resultado.ofertaDisciplinaId(),
                resultado.classroomCourseId(),
                resultado.canalSincronizacao(),
                resultado.totalItensRecebidos(),
                resultado.totalMateriaisNovos(),
                resultado.totalMateriaisDeduplicados(),
                resultado.totalMateriaisAtualizados(),
                resultado.totalEmbeddingsIndexados(),
                resultado.totalEmbeddingsReaproveitados(),
                resultado.totalEmbeddingsPendentes(),
                materiaisDto,
                resultado.avisos()
        );
    }
}

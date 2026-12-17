package br.com.ifba.classroom.controller;

import br.com.ifba.classroom.dto.ClassroomAtividadeGetResponseDto;
import br.com.ifba.classroom.dto.ClassroomTurmaGetResponseDto;
import br.com.ifba.classroom.dto.GoogleClassroomSincronizarRequestDto;
import br.com.ifba.classroom.dto.GoogleClassroomSincronizarResponseDto;
import br.com.ifba.classroom.entity.ClassroomAtividade;
import br.com.ifba.classroom.service.GoogleClassroomIService;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.JwtService;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Controlador REST autenticado para sincronização e consulta das matérias e atividades
 * individuais do usuário logado no Google Classroom (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/classroom")
@RequiredArgsConstructor
public class GoogleClassroomController {

    private final GoogleClassroomIService googleClassroomService;
    private final ObjectMapperUtil objectMapperUtil;
    private final JwtService jwtService;

    /**
     * Sincroniza as turmas ativas, atividades, submissões e materiais do Google Classroom
     * para o usuário autenticado, realizando upsert sem duplicar registros e retornando o
     * resumo consolidado com as listas atualizadas.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (requer sessão autenticada do usuário)
     * @param authorizationHeader Cabeçalho HTTP Authorization do usuário autenticado.
     * @param dto Corpo contendo a credencial de acesso do Google Classroom.
     * @return ResponseEntity contendo GoogleClassroomSincronizarResponseDto (200 OK).
     */
    @PostMapping(
            path = "/sincronizar",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<GoogleClassroomSincronizarResponseDto> sincronizar(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody(required = false) @Valid GoogleClassroomSincronizarRequestDto dto) {
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        String accessToken = dto != null ? dto.getAccessToken() : null;
        GoogleClassroomIService.ResultadoSincronizacao resultado =
                googleClassroomService.sincronizar(usuarioAutenticadoId, accessToken);

        List<ClassroomTurmaGetResponseDto> turmasDto = mapearTurmasDto(resultado.turmas());
        List<ClassroomAtividadeGetResponseDto> atividadesDto = mapearAtividadesDto(
                resultado.atividades(), resultado.nomesPorTurmaId());

        GoogleClassroomSincronizarResponseDto resposta = new GoogleClassroomSincronizarResponseDto(
                turmasDto.size(),
                atividadesDto.size(),
                resultado.totalPendentes(),
                resultado.sincronizadoEm(),
                turmasDto,
                atividadesDto
        );
        return ResponseEntity.status(HttpStatus.OK).body(resposta);
    }

    /**
     * Lista as matérias do Google Classroom sincronizadas para o usuário autenticado,
     * acompanhadas da contagem de atividades pendentes em cada matéria.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (isolado por usuário autenticado)
     * @param authorizationHeader Cabeçalho HTTP Authorization do usuário autenticado.
     * @return ResponseEntity contendo lista de ClassroomTurmaGetResponseDto (200 OK).
     */
    @GetMapping(path = "/turmas", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<ClassroomTurmaGetResponseDto>> listarTurmas(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader) {
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        List<GoogleClassroomIService.TurmaComPendencias> turmas =
                googleClassroomService.listarTurmas(usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.OK).body(mapearTurmasDto(turmas));
    }

    /**
     * Lista as atividades sincronizadas do Google Classroom pertencentes ao usuário autenticado,
     * com filtros opcionais por {@code turmaId} e {@code status} ({@code PENDENTE} ou
     * {@code ENTREGUE}), ordenadas pela data de entrega mais próxima primeiro.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (isolado por usuário autenticado)
     * @param authorizationHeader Cabeçalho HTTP Authorization do usuário autenticado.
     * @param turmaId Identificador opcional da matéria sincronizada.
     * @param status Situação opcional da entrega ({@code PENDENTE} ou {@code ENTREGUE}).
     * @return ResponseEntity contendo lista de ClassroomAtividadeGetResponseDto (200 OK).
     */
    @GetMapping(path = "/atividades", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<ClassroomAtividadeGetResponseDto>> listarAtividades(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestParam(name = "turmaId", required = false) Long turmaId,
            @RequestParam(name = "status", required = false) String status) {
        Long usuarioAutenticadoId = resolverUsuarioAutenticadoId(authorizationHeader);
        GoogleClassroomIService.ListaAtividadesResultado resultado =
                googleClassroomService.listarAtividades(usuarioAutenticadoId, turmaId, status);
        List<ClassroomAtividadeGetResponseDto> atividadesDto = mapearAtividadesDto(
                resultado.atividades(), resultado.nomesPorTurmaId());
        return ResponseEntity.status(HttpStatus.OK).body(atividadesDto);
    }

    private Long resolverUsuarioAutenticadoId(String authorizationHeader) {
        Long usuarioContexto = AuthContextHolder.getUsuarioId();
        if (usuarioContexto != null) {
            return usuarioContexto;
        }
        String token = jwtService.extrairTokenBearer(authorizationHeader);
        return jwtService.validarToken(token).usuarioId();
    }

    private List<ClassroomTurmaGetResponseDto> mapearTurmasDto(
            List<GoogleClassroomIService.TurmaComPendencias> turmas) {
        List<ClassroomTurmaGetResponseDto> dtos = new ArrayList<>(turmas.size());
        for (GoogleClassroomIService.TurmaComPendencias item : turmas) {
            ClassroomTurmaGetResponseDto dto = objectMapperUtil.map(
                    item.turma(), ClassroomTurmaGetResponseDto.class);
            dto.setAtividadesPendentes(item.atividadesPendentes());
            dtos.add(dto);
        }
        return dtos;
    }

    private List<ClassroomAtividadeGetResponseDto> mapearAtividadesDto(
            List<ClassroomAtividade> atividades,
            Map<Long, String> nomesPorTurmaId) {
        List<ClassroomAtividadeGetResponseDto> dtos = new ArrayList<>(atividades.size());
        for (ClassroomAtividade atividade : atividades) {
            ClassroomAtividadeGetResponseDto dto = objectMapperUtil.map(
                    atividade, ClassroomAtividadeGetResponseDto.class);
            dto.setTurmaNome(nomesPorTurmaId.get(atividade.getTurmaId()));
            dtos.add(dto);
        }
        return dtos;
    }
}

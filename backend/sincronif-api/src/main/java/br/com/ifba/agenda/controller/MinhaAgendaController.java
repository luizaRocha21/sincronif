package br.com.ifba.agenda.controller;

import br.com.ifba.agenda.dto.MinhaAgendaMesResponseDto;
import br.com.ifba.agenda.service.MinhaAgendaIService;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador REST autenticado para a Minha Agenda mensal do usuário logado no SincronIF (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/agenda")
@RequiredArgsConstructor
public class MinhaAgendaController {

    private final MinhaAgendaIService minhaAgendaService;
    private final JwtService jwtService;

    /**
     * Consulta a Minha Agenda mensal do usuário autenticado via JWT.
     * Para estudantes (ou membros de DA com perfil de estudante), retorna somente aulas e eventos
     * vinculados às suas matrículas ativas, eventos gerais do seu curso/campus, dias do calendário
     * base da modalidade do seu curso, compromissos pessoais e atividades do Classroom.
     *
     * @author Equipe SincronIF
     * @apiNote Rota autenticada protegida por JWT (/agenda/minha e /agenda/minha-mes).
     * @param authorizationHeader Cabeçalho HTTP Authorization no formato Bearer.
     * @param ano Ano de referência opcional (padrão: ano corrente; intervalo 2000..2100).
     * @param mes Mês de referência opcional (padrão: mês corrente; intervalo 1..12).
     * @param cursoCodigo Código/sigla opcional de curso (aplicado apenas a perfis não estudantis).
     * @return ResponseEntity contendo MinhaAgendaMesResponseDto (200 OK).
     */
    @GetMapping(path = {"/minha", "/minha-mes"}, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MinhaAgendaMesResponseDto> consultarMinhaAgendaMes(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) final String authorizationHeader,
            @RequestParam(name = "ano", required = false) final Integer ano,
            @RequestParam(name = "mes", required = false) final Integer mes,
            @RequestParam(name = "cursoCodigo", required = false) final String cursoCodigo) {
        final Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        final MinhaAgendaMesResponseDto resposta = minhaAgendaService.consultarMinhaAgendaMes(
                usuarioAutenticadoId, ano, mes, cursoCodigo);
        return ResponseEntity.status(HttpStatus.OK).body(resposta);
    }

    private Long extrairUsuarioAutenticadoId(final String authorizationHeader) {
        final Long usuarioContexto = AuthContextHolder.getUsuarioId();
        if (usuarioContexto != null) {
            return usuarioContexto;
        }
        final String token = jwtService.extrairTokenBearer(authorizationHeader);
        return jwtService.validarToken(token).usuarioId();
    }
}

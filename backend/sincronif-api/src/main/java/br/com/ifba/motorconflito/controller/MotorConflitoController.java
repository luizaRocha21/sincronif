package br.com.ifba.motorconflito.controller;

import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.infrastructure.security.JwtService;
import br.com.ifba.motorconflito.dto.AlunosImpactadosPorDocenteResponseDto;
import br.com.ifba.motorconflito.dto.DeteccaoConflitoResponseDto;
import br.com.ifba.motorconflito.dto.DetectarConflitoRequestDto;
import br.com.ifba.motorconflito.dto.SugestaoSlotsResponseDto;
import br.com.ifba.motorconflito.service.MotorConflitoEReposicaoIService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Controlador REST do motor determinístico de detecção de conflitos, apuração RF14 de
 * estudantes impactados por docente e ranqueamento de slots (VERDE/AMARELO) para datas de
 * prova e reposições, seguindo estritamente o fluxo Controller -> IService -> Repository
 * (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/motor-conflito")
@RequiredArgsConstructor
public class MotorConflitoController {

    private final MotorConflitoEReposicaoIService motorConflitoService;
    private final ObjectMapperUtil objectMapperUtil;
    private final JwtService jwtService;

    /**
     * Executa detecção determinística de conflitos para um evento acadêmico candidato antes de salvá-lo,
     * avaliando severidade (MODERADA/CRITICA), disponibilidade multi-curso e Camada 4 do docente e
     * regras normativas da modalidade (Res. 23/2019).
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (100% determinístico antes de qualquer chamada à IA)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param dto Dados do evento candidato a ser analisado.
     * @return ResponseEntity contendo DeteccaoConflitoResponseDto (200 OK).
     */
    @PostMapping(
            path = "/detectar",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<DeteccaoConflitoResponseDto> detectarConflitos(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody @Valid DetectarConflitoRequestDto dto) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        EventoAcademico eventoCandidato = objectMapperUtil.map(dto, EventoAcademico.class);
        DeteccaoConflitoResponseDto response = motorConflitoService.detectarConflitos(
                eventoCandidato, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    /**
     * Executa detecção determinística de conflitos para um evento acadêmico já persistido.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param eventoId Identificador único do evento acadêmico.
     * @return ResponseEntity contendo DeteccaoConflitoResponseDto (200 OK).
     */
    @GetMapping(path = "/detectar/{eventoId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DeteccaoConflitoResponseDto> detectarConflitosPorEventoId(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long eventoId) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        DeteccaoConflitoResponseDto response = motorConflitoService
                .detectarConflitosPorEventoId(eventoId, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    /**
     * Consulta RF14: lista estudantes vinculados às ofertas/sessões de um docente específico
     * impactados por um evento acadêmico, em projeção minimizada LGPD.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (RF14 com proteção anti-IDOR e projeção LGPD)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param eventoId Identificador único do evento acadêmico.
     * @param docenteId Identificador único do perfil docente consultado.
     * @return ResponseEntity contendo AlunosImpactadosPorDocenteResponseDto (200 OK).
     */
    @GetMapping(
            path = "/eventos/{eventoId}/alunos-impactados/docente/{docenteId}",
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<AlunosImpactadosPorDocenteResponseDto> listarAlunosImpactadosPorDocente(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long eventoId,
            @PathVariable Long docenteId) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        AlunosImpactadosPorDocenteResponseDto response = motorConflitoService
                .listarAlunosImpactadosPorDocente(eventoId, docenteId, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    /**
     * Sugere e ranqueia determinísticamente (0-100, VERDE ou AMARELO) as melhores datas e faixas
     * horárias para aplicação de prova de uma oferta, incluindo dias regulares, dias fora do dia
     * regular e Sábados de Referência.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param ofertaId Identificador único da oferta de disciplina.
     * @param dataInicio Data inicial opcional da janela de busca (ISO yyyy-MM-dd).
     * @param dataFim Data final opcional da janela de busca (ISO yyyy-MM-dd).
     * @param limite Quantidade máxima de slots retornados (padrão 15, máximo 50).
     * @return ResponseEntity contendo SugestaoSlotsResponseDto (200 OK).
     */
    @GetMapping(
            path = "/ofertas/{ofertaId}/sugerir-datas-prova",
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<SugestaoSlotsResponseDto> sugerirMelhoresDatasProva(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long ofertaId,
            @RequestParam(name = "dataInicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(name = "dataFim", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(name = "limite", required = false) Integer limite) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        SugestaoSlotsResponseDto response = motorConflitoService
                .sugerirMelhoresDatasProva(ofertaId, dataInicio, dataFim, limite, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    /**
     * Calcula e ranqueia determinísticamente (0-100, VERDE ou AMARELO) opções de reposição para
     * uma sessão de aula, incluindo dias fora do horário regular e Sábados de Referência.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param sessaoOrigemId Identificador único da sessão de aula de origem.
     * @param dataInicio Data inicial opcional da janela de busca (ISO yyyy-MM-dd).
     * @param dataFim Data final opcional da janela de busca (ISO yyyy-MM-dd).
     * @param limite Quantidade máxima de slots retornados (padrão 15, máximo 50).
     * @return ResponseEntity contendo SugestaoSlotsResponseDto (200 OK).
     */
    @GetMapping(
            path = "/sessoes/{sessaoOrigemId}/opcoes-reposicao",
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<SugestaoSlotsResponseDto> calcularOpcoesReposicao(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable Long sessaoOrigemId,
            @RequestParam(name = "dataInicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(name = "dataFim", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(name = "limite", required = false) Integer limite) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        SugestaoSlotsResponseDto response = motorConflitoService
                .calcularOpcoesReposicao(sessaoOrigemId, dataInicio, dataFim, limite, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    private Long extrairUsuarioAutenticadoId(String authorizationHeader) {
        String token = jwtService.extrairTokenBearer(authorizationHeader);
        return jwtService.validarToken(token).usuarioId();
    }
}

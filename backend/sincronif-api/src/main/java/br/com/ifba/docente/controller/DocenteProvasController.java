package br.com.ifba.docente.controller;

import br.com.ifba.docente.dto.DocenteColegaDto;
import br.com.ifba.docente.dto.DocenteProvaRequestDto;
import br.com.ifba.docente.dto.DocenteProvaResponseDto;
import br.com.ifba.docente.dto.SugestaoDiasProvaResponseDto;
import br.com.ifba.docente.service.DocenteProvaIService;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Controlador REST dedicado ao Motor de Cálculo do Melhor Dia para Prova, CRUD de provas/avaliações
 * do docente autenticado e listagem de colegas docentes do mesmo curso (padrão PRG04).
 * <p>
 * Toda identidade docente é resolvida estritamente a partir do token JWT validado via
 * {@link AuthContextHolder#getUsuarioIdObrigatorio()}.
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/docente")
@RequiredArgsConstructor
public class DocenteProvasController {

    private final DocenteProvaIService docenteProvaService;

    /**
     * Calcula o ranking de melhores dias e faixas oficiais para agendamento de prova/avaliação,
     * cruzando horários regulares e sessões dos alunos matriculados, sobrecarga de provas no mesmo dia,
     * impacto de extensão sobre a aula seguinte e deslocamento intermunicipal.
     */
    @GetMapping(path = "/provas/sugestoes", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SugestaoDiasProvaResponseDto> sugerirMelhoresDiasProva(
            @RequestParam(name = "ofertaDisciplinaId") Long ofertaDisciplinaId,
            @RequestParam(name = "dataInicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(name = "dataFim", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(name = "impactaOutrosHorarios", required = false, defaultValue = "false")
            boolean impactaOutrosHorarios,
            @RequestParam(name = "minutosExtensaoProva", required = false, defaultValue = "0")
            int minutosExtensaoProva) {
        Long usuarioId = AuthContextHolder.getUsuarioIdObrigatorio();
        SugestaoDiasProvaResponseDto resposta = docenteProvaService.sugerirMelhoresDiasProva(
                ofertaDisciplinaId,
                dataInicio,
                dataFim,
                impactaOutrosHorarios,
                minutosExtensaoProva,
                usuarioId
        );
        return ResponseEntity.status(HttpStatus.OK).body(resposta);
    }

    /**
     * Lista as próximas provas e avaliações ativas das ofertas do docente autenticado.
     */
    @GetMapping(path = "/provas", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<DocenteProvaResponseDto>> listarMinhasProvas(
            @RequestParam(name = "ofertaDisciplinaId", required = false) Long ofertaDisciplinaId) {
        Long usuarioId = AuthContextHolder.getUsuarioIdObrigatorio();
        List<DocenteProvaResponseDto> resposta =
                docenteProvaService.listarMinhasProvas(usuarioId, ofertaDisciplinaId);
        return ResponseEntity.status(HttpStatus.OK).body(resposta);
    }

    /**
     * Cadastra uma nova prova/avaliação para uma oferta pertencente ao docente autenticado
     * e retorna o evento salvo acompanhado de {@code conflitosDetectados}.
     */
    @PostMapping(
            path = "/provas",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<DocenteProvaResponseDto> criarProva(
            @RequestBody @Valid DocenteProvaRequestDto dto) {
        Long usuarioId = AuthContextHolder.getUsuarioIdObrigatorio();
        DocenteProvaResponseDto criada = docenteProvaService.criarProva(dto, usuarioId);
        return ResponseEntity.status(HttpStatus.CREATED).body(criada);
    }

    /**
     * Atualiza data, faixa de horário ou detalhes de uma prova/avaliação pertencente ao docente autenticado
     * e retorna o evento atualizado acompanhado de {@code conflitosDetectados}.
     */
    @PutMapping(
            path = "/provas/{id}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<DocenteProvaResponseDto> atualizarProva(
            @PathVariable Long id,
            @RequestBody @Valid DocenteProvaRequestDto dto) {
        Long usuarioId = AuthContextHolder.getUsuarioIdObrigatorio();
        DocenteProvaResponseDto atualizada = docenteProvaService.atualizarProva(id, dto, usuarioId);
        return ResponseEntity.status(HttpStatus.OK).body(atualizada);
    }

    /**
     * Remove logicamente (soft delete) uma prova/avaliação pertencente ao docente autenticado.
     */
    @DeleteMapping(path = "/provas/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> excluirProva(@PathVariable Long id) {
        Long usuarioId = AuthContextHolder.getUsuarioIdObrigatorio();
        docenteProvaService.excluirProva(id, usuarioId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Lista os colegas docentes ativos que atuam nos mesmos cursos do docente autenticado,
     * com nome completo real e suas disciplinas/ofertas ativas, para abertura de mediação.
     */
    @GetMapping(path = "/colegas", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<DocenteColegaDto>> listarColegas() {
        Long usuarioId = AuthContextHolder.getUsuarioIdObrigatorio();
        List<DocenteColegaDto> colegas = docenteProvaService.listarColegas(usuarioId);
        return ResponseEntity.status(HttpStatus.OK).body(colegas);
    }
}

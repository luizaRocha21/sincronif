package br.com.ifba.docente.controller;

import br.com.ifba.docente.dto.CalendarioTurmasDocenteResponseDto;
import br.com.ifba.docente.dto.DocenteMaterialPostRequestDto;
import br.com.ifba.docente.dto.OfertaAlunosResponseDto;
import br.com.ifba.docente.dto.SessaoAlunosHorariosResponseDto;
import br.com.ifba.docente.service.DocenteOperacionalIService;
import br.com.ifba.infrastructure.mapper.ObjectMapperUtil;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.material.dto.MaterialClassroomGetResponseDto;
import br.com.ifba.material.entity.MaterialClassroom;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Controlador REST operacional do perfil DOCENTE: consulta de alunos e horários de
 * deslocamento por sessão/oferta, gestão de materiais das turmas ({@code materiais_classroom})
 * e Calendário das Turmas restrito aos cursos de {@code docentes_cursos} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/docente")
@RequiredArgsConstructor
public class DocenteOperacionalController {

    private final DocenteOperacionalIService docenteOperacionalService;
    private final ObjectMapperUtil objectMapperUtil;

    /**
     * Lista os alunos matriculados e métricas de deslocamento em tempo real para uma sessão de aula do docente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (calcula deslocamento e aula única em tempo real com validação de propriedade)
     * @param sessaoId Identificador único da sessão de aula.
     * @return ResponseEntity contendo SessaoAlunosHorariosResponseDto (200 OK).
     */
    @GetMapping(path = "/sessoes/{sessaoId}/alunos-horarios", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SessaoAlunosHorariosResponseDto> listarAlunosHorariosDaSessao(
            @PathVariable Long sessaoId) {
        Long usuarioId = AuthContextHolder.getUsuarioIdObrigatorio();
        SessaoAlunosHorariosResponseDto resposta =
                docenteOperacionalService.listarAlunosHorariosDaSessao(sessaoId, usuarioId);
        return ResponseEntity.status(HttpStatus.OK).body(resposta);
    }

    /**
     * Lista os alunos matriculados e métricas de deslocamento de uma oferta de disciplina do docente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (valida vínculo do docente responsável ou de apoio com a oferta)
     * @param ofertaId Identificador único da oferta de disciplina.
     * @param dataReferencia Data de referência opcional para apuração de aula única (padrão: hoje).
     * @return ResponseEntity contendo OfertaAlunosResponseDto (200 OK).
     */
    @GetMapping(path = "/ofertas/{ofertaId}/alunos", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OfertaAlunosResponseDto> listarAlunosDaOferta(
            @PathVariable Long ofertaId,
            @RequestParam(name = "dataReferencia", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataReferencia) {
        Long usuarioId = AuthContextHolder.getUsuarioIdObrigatorio();
        OfertaAlunosResponseDto resposta =
                docenteOperacionalService.listarAlunosDaOferta(ofertaId, dataReferencia, usuarioId);
        return ResponseEntity.status(HttpStatus.OK).body(resposta);
    }

    /**
     * Lista os materiais cadastrados em {@code materiais_classroom} de uma oferta pertencente ao docente.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (suporte à aba Turmas & Materiais do docente)
     * @param ofertaId Identificador único da oferta de disciplina.
     * @return ResponseEntity contendo lista de MaterialClassroomGetResponseDto (200 OK).
     */
    @GetMapping(path = "/ofertas/{ofertaId}/materiais", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<MaterialClassroomGetResponseDto>> listarMateriaisDaOferta(
            @PathVariable Long ofertaId) {
        Long usuarioId = AuthContextHolder.getUsuarioIdObrigatorio();
        List<MaterialClassroom> materiais =
                docenteOperacionalService.listarMateriaisDaOferta(ofertaId, usuarioId);
        List<MaterialClassroomGetResponseDto> dtos =
                objectMapperUtil.mapAll(materiais, MaterialClassroomGetResponseDto.class);
        return ResponseEntity.status(HttpStatus.OK).body(dtos);
    }

    /**
     * Publica um novo material de aula na tabela {@code materiais_classroom} para uma oferta do docente,
     * disponibilizando-o imediatamente aos estudantes no Resumo Ancorado e no Simulado.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (valida propriedade da oferta e protocolo seguro http/https para URLs)
     * @param ofertaId Identificador único da oferta de disciplina.
     * @param dto Dados do material a ser publicado.
     * @return ResponseEntity contendo MaterialClassroomGetResponseDto criado (201 Created).
     */
    @PostMapping(
            path = "/ofertas/{ofertaId}/materiais",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<MaterialClassroomGetResponseDto> publicarMaterialNaOferta(
            @PathVariable Long ofertaId,
            @RequestBody @Valid DocenteMaterialPostRequestDto dto) {
        Long usuarioId = AuthContextHolder.getUsuarioIdObrigatorio();
        MaterialClassroom salvo =
                docenteOperacionalService.publicarMaterialNaOferta(ofertaId, dto, usuarioId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(objectMapperUtil.map(salvo, MaterialClassroomGetResponseDto.class));
    }

    /**
     * Remove um material de aula pertencente a uma oferta do docente autenticado.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (valida que a oferta do material pertence ao docente autenticado)
     * @param id Identificador único do material em {@code materiais_classroom}.
     * @return ResponseEntity vazio (204 No Content).
     */
    @DeleteMapping(path = "/materiais/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> removerMaterial(@PathVariable Long id) {
        Long usuarioId = AuthContextHolder.getUsuarioIdObrigatorio();
        docenteOperacionalService.removerMaterialDoDocente(id, usuarioId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /**
     * Consulta o Calendário das Turmas do docente, restrito aos cursos vinculados em {@code docentes_cursos},
     * sem duplicidade de sábados letivos e com a flag {@code ehMinhaDisciplina} em cada item.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (permite evitar conflitos de datas com provas/atividades do mesmo curso)
     * @param ano Ano opcional (padrão: ano atual).
     * @param mes Mês opcional (1..12, padrão: mês atual).
     * @param cursoId Curso opcional (deve pertencer a {@code docentes_cursos} do docente).
     * @return ResponseEntity contendo CalendarioTurmasDocenteResponseDto (200 OK).
     */
    @GetMapping(path = "/calendario-turmas", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CalendarioTurmasDocenteResponseDto> consultarCalendarioTurmas(
            @RequestParam(name = "ano", required = false) Integer ano,
            @RequestParam(name = "mes", required = false) Integer mes,
            @RequestParam(name = "cursoId", required = false) Long cursoId) {
        Long usuarioId = AuthContextHolder.getUsuarioIdObrigatorio();
        CalendarioTurmasDocenteResponseDto resposta =
                docenteOperacionalService.consultarCalendarioTurmas(usuarioId, ano, mes, cursoId);
        return ResponseEntity.status(HttpStatus.OK).body(resposta);
    }
}

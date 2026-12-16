package br.com.ifba.docente.service;

import br.com.ifba.docente.dto.CalendarioTurmasDocenteResponseDto;
import br.com.ifba.docente.dto.DocenteMaterialPostRequestDto;
import br.com.ifba.docente.dto.OfertaAlunosResponseDto;
import br.com.ifba.docente.dto.SessaoAlunosHorariosResponseDto;
import br.com.ifba.material.entity.MaterialClassroom;

import java.time.LocalDate;
import java.util.List;

/**
 * Contrato de serviço para operações dedicadas do perfil DOCENTE:
 * consulta de alunos/horários de deslocamento por sessão ou oferta, gestão de materiais
 * da turma ({@code materiais_classroom}) e Calendário das Turmas escopado a {@code docentes_cursos}
 * (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface DocenteOperacionalIService {

    SessaoAlunosHorariosResponseDto listarAlunosHorariosDaSessao(Long sessaoId, Long usuarioAutenticadoId);

    OfertaAlunosResponseDto listarAlunosDaOferta(Long ofertaId, LocalDate dataReferencia, Long usuarioAutenticadoId);

    List<MaterialClassroom> listarMateriaisDaOferta(Long ofertaId, Long usuarioAutenticadoId);

    MaterialClassroom publicarMaterialNaOferta(
            Long ofertaId, DocenteMaterialPostRequestDto dto, Long usuarioAutenticadoId);

    void removerMaterialDoDocente(Long materialId, Long usuarioAutenticadoId);

    CalendarioTurmasDocenteResponseDto consultarCalendarioTurmas(
            Long usuarioAutenticadoId, Integer ano, Integer mes, Long cursoId);
}

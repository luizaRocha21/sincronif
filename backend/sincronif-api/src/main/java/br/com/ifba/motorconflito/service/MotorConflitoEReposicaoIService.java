package br.com.ifba.motorconflito.service;

import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.motorconflito.dto.AlunosImpactadosPorDocenteResponseDto;
import br.com.ifba.motorconflito.dto.DeteccaoConflitoResponseDto;
import br.com.ifba.motorconflito.dto.SugestaoSlotsResponseDto;

import java.time.LocalDate;

/**
 * Contrato de serviço do motor determinístico de detecção de conflitos, validação normativa
 * por modalidade (Strategy + Factory), consulta RF14 de estudantes impactados por docente
 * e ranqueamento de slots (0 a 100, VERDE/AMARELO) para provas e reposições (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface MotorConflitoEReposicaoIService {

    DeteccaoConflitoResponseDto detectarConflitos(EventoAcademico evento);

    DeteccaoConflitoResponseDto detectarConflitos(EventoAcademico evento, Long usuarioAutenticadoId);

    DeteccaoConflitoResponseDto detectarConflitosPorEventoId(Long eventoId, Long usuarioAutenticadoId);

    AlunosImpactadosPorDocenteResponseDto listarAlunosImpactadosPorDocente(Long eventoId, Long docenteId);

    AlunosImpactadosPorDocenteResponseDto listarAlunosImpactadosPorDocente(
            Long eventoId, Long docenteId, Long usuarioAutenticadoId);

    SugestaoSlotsResponseDto sugerirMelhoresDatasProva(Long ofertaId);

    SugestaoSlotsResponseDto sugerirMelhoresDatasProva(
            Long ofertaId, LocalDate dataInicio, LocalDate dataFim, Integer limite, Long usuarioAutenticadoId);

    SugestaoSlotsResponseDto calcularOpcoesReposicao(Long sessaoOrigemId);

    SugestaoSlotsResponseDto calcularOpcoesReposicao(
            Long sessaoOrigemId, LocalDate dataInicio, LocalDate dataFim, Integer limite, Long usuarioAutenticadoId);
}

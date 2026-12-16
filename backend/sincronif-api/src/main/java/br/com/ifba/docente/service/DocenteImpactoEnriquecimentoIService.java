package br.com.ifba.docente.service;

import br.com.ifba.evento.dto.EventoAcademicoGetResponseDto;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.sessaoaula.dto.SessaoAulaGetResponseDto;
import br.com.ifba.sessaoaula.entity.SessaoAula;

import java.util.List;
import java.util.Set;

/**
 * Contrato de serviço para enriquecimento de nomes reais (docente, disciplina e turma),
 * cálculo de abrangência de eventos ({@code CAMPUS}, {@code CURSO}, {@code DISCIPLINA})
 * e detecção de impacto nas aulas do docente autenticado (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface DocenteImpactoEnriquecimentoIService {

    void enriquecerSessoesDto(
            List<SessaoAula> sessoes,
            List<SessaoAulaGetResponseDto> dtos,
            Long usuarioAutenticadoId);

    void enriquecerEventosDto(
            List<EventoAcademico> eventos,
            List<EventoAcademicoGetResponseDto> dtos,
            Long usuarioAutenticadoId,
            Set<Long> ofertasDocenteIds);
}

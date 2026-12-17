package br.com.ifba.docente.service;

import br.com.ifba.docente.dto.DocenteColegaDto;
import br.com.ifba.docente.dto.DocenteProvaRequestDto;
import br.com.ifba.docente.dto.DocenteProvaResponseDto;
import br.com.ifba.docente.dto.SugestaoDiasProvaResponseDto;

import java.time.LocalDate;
import java.util.List;

/**
 * Contrato de serviço para o Motor de Cálculo do Melhor Dia para Prova, CRUD de provas/avaliações
 * do docente autenticado e listagem de colegas docentes dos mesmos cursos (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface DocenteProvaIService {

    SugestaoDiasProvaResponseDto sugerirMelhoresDiasProva(
            Long ofertaDisciplinaId,
            LocalDate dataInicio,
            LocalDate dataFim,
            boolean impactaOutrosHorarios,
            int minutosExtensaoProva,
            Long usuarioAutenticadoId
    );

    List<DocenteProvaResponseDto> listarMinhasProvas(Long usuarioAutenticadoId, Long ofertaDisciplinaId);

    DocenteProvaResponseDto criarProva(DocenteProvaRequestDto dto, Long usuarioAutenticadoId);

    DocenteProvaResponseDto atualizarProva(Long eventoId, DocenteProvaRequestDto dto, Long usuarioAutenticadoId);

    void excluirProva(Long eventoId, Long usuarioAutenticadoId);

    List<DocenteColegaDto> listarColegas(Long usuarioAutenticadoId);
}

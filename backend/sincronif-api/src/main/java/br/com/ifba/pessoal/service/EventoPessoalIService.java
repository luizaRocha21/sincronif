package br.com.ifba.pessoal.service;

import br.com.ifba.classroom.entity.ClassroomAtividade;
import br.com.ifba.infrastructure.enums.CategoriaEventoPessoalEnum;
import br.com.ifba.pessoal.dto.GerarMarcosTccRequestDto;
import br.com.ifba.pessoal.dto.ProgressoComplementarResponseDto;
import br.com.ifba.pessoal.entity.EventoPessoal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Interface de contrato de serviço para {@link EventoPessoal} (Camada 4 - agenda privada
 * estritamente isolada por usuário autenticado, integrada às atividades sincronizadas do
 * Google Classroom, marcos automáticos de TCC e acompanhamento de Estágio 200h / Atividades
 * Complementares 100h - padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface EventoPessoalIService {

    Page<EventoPessoal> findAllByUsuario(
            Long usuarioAutenticadoId,
            CategoriaEventoPessoalEnum categoria,
            LocalDate dataInicio,
            LocalDate dataFim,
            Pageable pageable);

    Page<ItemAgendaPessoalIntegrada> consultarAgendaIntegrada(
            Long usuarioAutenticadoId,
            String categoria,
            LocalDate dataInicio,
            LocalDate dataFim,
            Pageable pageable);

    EventoPessoal findByIdAndUsuario(Long id, Long usuarioAutenticadoId);

    EventoPessoal save(EventoPessoal evento, Long usuarioAutenticadoId);

    void update(EventoPessoal evento, Long usuarioAutenticadoId);

    EventoPessoal alterarConcluido(Long id, Boolean concluido, Long usuarioAutenticadoId);

    void delete(Long id, Long usuarioAutenticadoId);

    MarcosTccGeradosResultado gerarMarcosTcc(
            Long periodoLetivoId,
            GerarMarcosTccRequestDto request,
            Long usuarioAutenticadoId);

    ProgressoComplementarResponseDto obterProgressoComplementar(Long usuarioAutenticadoId);

    /**
     * Item unificado da agenda pessoal do usuário, representando um compromisso pessoal
     * ({@link EventoPessoal}) ou uma atividade sincronizada do Google Classroom
     * ({@link ClassroomAtividade}) com data de entrega.
     */
    record ItemAgendaPessoalIntegrada(
            EventoPessoal eventoPessoal,
            ClassroomAtividade atividadeClassroom,
            String materiaNome,
            LocalDate dataReferencia,
            LocalTime horaReferencia,
            String tituloOrdenacao
    ) {
        public boolean ehClassroom() {
            return this.atividadeClassroom != null;
        }
    }
}

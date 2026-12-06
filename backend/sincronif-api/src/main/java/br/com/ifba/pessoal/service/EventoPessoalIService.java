package br.com.ifba.pessoal.service;

import br.com.ifba.infrastructure.enums.CategoriaEventoPessoalEnum;
import br.com.ifba.pessoal.dto.GerarMarcosTccRequestDto;
import br.com.ifba.pessoal.dto.ProgressoComplementarResponseDto;
import br.com.ifba.pessoal.entity.EventoPessoal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;

/**
 * Interface de contrato de serviço para {@link EventoPessoal} (Camada 4 - agenda privada
 * estritamente isolada por usuário autenticado, marcos automáticos de TCC e acompanhamento
 * de Estágio 200h / Atividades Complementares 100h - padrão PRG04).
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

    EventoPessoal findByIdAndUsuario(Long id, Long usuarioAutenticadoId);

    EventoPessoal save(EventoPessoal evento, Long usuarioAutenticadoId);

    void update(EventoPessoal evento, Long usuarioAutenticadoId);

    void delete(Long id, Long usuarioAutenticadoId);

    MarcosTccGeradosResultado gerarMarcosTcc(
            Long periodoLetivoId,
            GerarMarcosTccRequestDto request,
            Long usuarioAutenticadoId);

    ProgressoComplementarResponseDto obterProgressoComplementar(Long usuarioAutenticadoId);
}

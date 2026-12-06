package br.com.ifba.auditoria.service;

import br.com.ifba.auditoria.entity.AuditoriaLog;
import br.com.ifba.auditoria.repository.AuditoriaLogRepository;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Implementação do serviço de auditoria somente leitura para API e append-only interno (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class AuditoriaLogService implements AuditoriaLogIService {

    private final AuditoriaLogRepository auditoriaLogRepository;

    @Override
    public Page<AuditoriaLog> findAll(Pageable pageable) {
        log.info("Consultando trilha de auditoria paginada - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return auditoriaLogRepository.findAll(pageable);
    }

    @Override
    public Page<AuditoriaLog> findByUsuarioId(Long usuarioId, Pageable pageable) {
        return auditoriaLogRepository.findByUsuarioId(usuarioId, pageable);
    }

    @Override
    public Page<AuditoriaLog> findByCursoId(Long cursoId, Pageable pageable) {
        return auditoriaLogRepository.findByCursoId(cursoId, pageable);
    }

    @Override
    public Page<AuditoriaLog> findByAcao(AcaoAuditoriaEnum acao, Pageable pageable) {
        return auditoriaLogRepository.findByAcao(acao, pageable);
    }

    @Override
    public AuditoriaLog findById(Long id) {
        return auditoriaLogRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Registro de auditoria não encontrado para o ID: " + id));
    }

    @Override
    @Transactional
    public AuditoriaLog registrar(
            Long usuarioId,
            Long cursoId,
            Long modalidadeId,
            AcaoAuditoriaEnum acao,
            String entidadeAfetada,
            Long registroAfetadoId,
            String ipOrigem) {
        AuditoriaLog registro = new AuditoriaLog();
        registro.setUsuarioId(usuarioId);
        registro.setCursoId(cursoId);
        registro.setModalidadeId(modalidadeId);
        registro.setAcao(acao);
        registro.setEntidadeAfetada(entidadeAfetada);
        registro.setRegistroAfetadoId(registroAfetadoId);
        registro.setIpOrigem(ipOrigem);
        registro.setDataOcorrencia(LocalDate.now());
        registro.setCriadoEm(OffsetDateTime.now());

        log.info("Registrando evento de auditoria {} em {} (ID registro: {})",
                acao, entidadeAfetada, registroAfetadoId);
        return auditoriaLogRepository.save(registro);
    }
}

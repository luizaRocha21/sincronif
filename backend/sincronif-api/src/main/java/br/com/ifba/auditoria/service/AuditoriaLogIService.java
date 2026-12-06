package br.com.ifba.auditoria.service;

import br.com.ifba.auditoria.entity.AuditoriaLog;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Interface de contrato de serviço para consulta somente leitura e registro interno
 * de eventos de auditoria (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface AuditoriaLogIService {

    Page<AuditoriaLog> findAll(Pageable pageable);

    Page<AuditoriaLog> findByUsuarioId(Long usuarioId, Pageable pageable);

    Page<AuditoriaLog> findByCursoId(Long cursoId, Pageable pageable);

    Page<AuditoriaLog> findByAcao(AcaoAuditoriaEnum acao, Pageable pageable);

    AuditoriaLog findById(Long id);

    AuditoriaLog registrar(
            Long usuarioId,
            Long cursoId,
            Long modalidadeId,
            AcaoAuditoriaEnum acao,
            String entidadeAfetada,
            Long registroAfetadoId,
            String ipOrigem
    );
}

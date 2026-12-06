package br.com.ifba.auditoria.repository;

import br.com.ifba.auditoria.entity.AuditoriaLog;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositório Spring Data JPA para consulta paginada da trilha de auditoria (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface AuditoriaLogRepository extends JpaRepository<AuditoriaLog, Long> {

    Page<AuditoriaLog> findByUsuarioId(Long usuarioId, Pageable pageable);

    Page<AuditoriaLog> findByCursoId(Long cursoId, Pageable pageable);

    Page<AuditoriaLog> findByAcao(AcaoAuditoriaEnum acao, Pageable pageable);
}

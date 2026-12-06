package br.com.ifba.periodoletivo.repository;

import br.com.ifba.periodoletivo.entity.SubperiodoLetivo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositório Spring Data JPA para a entidade SubperiodoLetivo (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface SubperiodoLetivoRepository extends JpaRepository<SubperiodoLetivo, Long> {

    Page<SubperiodoLetivo> findByPeriodoLetivoId(Long periodoLetivoId, Pageable pageable);

    boolean existsByPeriodoLetivoIdAndOrdem(Long periodoLetivoId, Integer ordem);

    boolean existsByPeriodoLetivoIdAndOrdemAndIdNot(Long periodoLetivoId, Integer ordem, Long id);
}

package br.com.ifba.periodoletivo.repository;

import br.com.ifba.periodoletivo.entity.DiaCalendarioBase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade DiaCalendarioBase (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface DiaCalendarioBaseRepository extends JpaRepository<DiaCalendarioBase, Long> {

    Page<DiaCalendarioBase> findByPeriodoLetivoId(Long periodoLetivoId, Pageable pageable);

    Optional<DiaCalendarioBase> findByPeriodoLetivoIdAndDataReferencia(
            Long periodoLetivoId, LocalDate dataReferencia);

    List<DiaCalendarioBase> findByPeriodoLetivoIdAndDataReferenciaBetween(
            Long periodoLetivoId, LocalDate dataInicio, LocalDate dataFim);

    boolean existsByPeriodoLetivoIdAndDataReferencia(Long periodoLetivoId, LocalDate dataReferencia);

    boolean existsByPeriodoLetivoIdAndDataReferenciaAndIdNot(
            Long periodoLetivoId, LocalDate dataReferencia, Long id);
}

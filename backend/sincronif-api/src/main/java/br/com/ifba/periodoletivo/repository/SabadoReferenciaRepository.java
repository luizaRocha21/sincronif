package br.com.ifba.periodoletivo.repository;

import br.com.ifba.periodoletivo.entity.SabadoReferencia;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade SabadoReferencia (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface SabadoReferenciaRepository extends JpaRepository<SabadoReferencia, Long> {

    Page<SabadoReferencia> findByPeriodoLetivoId(Long periodoLetivoId, Pageable pageable);

    Optional<SabadoReferencia> findByPeriodoLetivoIdAndDataSabado(
            Long periodoLetivoId, LocalDate dataSabado);

    List<SabadoReferencia> findByPeriodoLetivoIdAndDataSabadoBetween(
            Long periodoLetivoId, LocalDate dataInicio, LocalDate dataFim);

    boolean existsByPeriodoLetivoIdAndDataSabado(Long periodoLetivoId, LocalDate dataSabado);

    boolean existsByPeriodoLetivoIdAndDataSabadoAndIdNot(
            Long periodoLetivoId, LocalDate dataSabado, Long id);
}

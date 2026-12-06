package br.com.ifba.faixahorario.repository;

import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.infrastructure.enums.TurnoEnum;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade FaixaHorarioCampus (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface FaixaHorarioCampusRepository extends JpaRepository<FaixaHorarioCampus, Long> {

    Optional<FaixaHorarioCampus> findByCodigoIgnoreCase(String codigo);

    Optional<FaixaHorarioCampus> findByCodigoIgnoreCaseAndTurno(String codigo, TurnoEnum turno);

    List<FaixaHorarioCampus> findByAtivaTrueOrderByOrdemAsc();

    Page<FaixaHorarioCampus> findByTurno(TurnoEnum turno, Pageable pageable);

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);
}

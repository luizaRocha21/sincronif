package br.com.ifba.oferta.repository;

import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import br.com.ifba.oferta.entity.HorarioOferta;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * Repositório Spring Data JPA para a entidade HorarioOferta (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface HorarioOfertaRepository extends JpaRepository<HorarioOferta, Long> {

    Page<HorarioOferta> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable);

    List<HorarioOferta> findByOfertaDisciplinaIdAndAtivoTrue(Long ofertaDisciplinaId);

    List<HorarioOferta> findByOfertaDisciplinaIdInAndAtivoTrue(Collection<Long> ofertaDisciplinaIds);

    boolean existsByOfertaDisciplinaIdAndDiaSemanaAndFaixaHorarioId(
            Long ofertaDisciplinaId, DiaSemanaEnum diaSemana, Long faixaHorarioId);

    boolean existsByOfertaDisciplinaIdAndDiaSemanaAndFaixaHorarioIdAndIdNot(
            Long ofertaDisciplinaId, DiaSemanaEnum diaSemana, Long faixaHorarioId, Long id);
}

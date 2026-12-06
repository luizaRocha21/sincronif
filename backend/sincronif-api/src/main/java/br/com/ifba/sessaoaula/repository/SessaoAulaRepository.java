package br.com.ifba.sessaoaula.repository;

import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade SessaoAula com suporte a soft delete (excluidoEm) (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface SessaoAulaRepository extends JpaRepository<SessaoAula, Long> {

    Page<SessaoAula> findByExcluidoEmIsNull(Pageable pageable);

    Page<SessaoAula> findByCursoIdAndExcluidoEmIsNull(Long cursoId, Pageable pageable);

    Page<SessaoAula> findByOfertaDisciplinaIdAndExcluidoEmIsNull(Long ofertaDisciplinaId, Pageable pageable);

    Page<SessaoAula> findByDataAulaAndExcluidoEmIsNull(LocalDate dataAula, Pageable pageable);

    Optional<SessaoAula> findByIdAndExcluidoEmIsNull(Long id);

    boolean existsByOfertaDisciplinaIdAndFaixaHorarioIdAndDataAulaAndExcluidoEmIsNull(
            Long ofertaDisciplinaId, Long faixaHorarioId, LocalDate dataAula);

    boolean existsByOfertaDisciplinaIdAndFaixaHorarioIdAndDataAulaAndExcluidoEmIsNullAndIdNot(
            Long ofertaDisciplinaId, Long faixaHorarioId, LocalDate dataAula, Long id);

    List<SessaoAula> findByOfertaDisciplinaIdAndExcluidoEmIsNullOrderByDataAulaAsc(Long ofertaDisciplinaId);

    List<SessaoAula> findByDataAulaAndExcluidoEmIsNull(LocalDate dataAula);

    List<SessaoAula> findByDataAulaAndStatusAndExcluidoEmIsNull(LocalDate dataAula, StatusSessaoAulaEnum status);

    List<SessaoAula> findByDocenteEfetivoIdAndDataAulaAndExcluidoEmIsNull(
            Long docenteEfetivoId, LocalDate dataAula);

    List<SessaoAula> findByDataAulaBetweenAndExcluidoEmIsNull(
            LocalDate dataInicio, LocalDate dataFim);

    List<SessaoAula> findByDocenteEfetivoIdAndDataAulaBetweenAndExcluidoEmIsNull(
            Long docenteEfetivoId, LocalDate dataInicio, LocalDate dataFim);

    List<SessaoAula> findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
            Collection<Long> ofertaDisciplinaIds, LocalDate dataInicio, LocalDate dataFim);
}

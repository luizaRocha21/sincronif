package br.com.ifba.matricula.repository;

import br.com.ifba.infrastructure.enums.OrigemMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.matricula.entity.Matricula;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade Matricula (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface MatriculaRepository extends JpaRepository<Matricula, Long> {

    Page<Matricula> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable);

    Page<Matricula> findByPerfilEstudanteId(Long perfilEstudanteId, Pageable pageable);

    List<Matricula> findByPerfilEstudanteIdAndStatus(Long perfilEstudanteId, StatusMatriculaEnum status);

    List<Matricula> findByPerfilEstudanteIdInAndStatus(
            Collection<Long> perfilEstudanteIds, StatusMatriculaEnum status);

    List<Matricula> findByOfertaDisciplinaIdAndStatus(Long ofertaDisciplinaId, StatusMatriculaEnum status);

    List<Matricula> findByOfertaDisciplinaIdInAndStatus(
            Collection<Long> ofertaDisciplinaIds, StatusMatriculaEnum status);

    Optional<Matricula> findByOfertaDisciplinaIdAndPerfilEstudanteId(
            Long ofertaDisciplinaId, Long perfilEstudanteId);

    Optional<Matricula> findByPerfilEstudanteIdAndDiarioSuapLocalIgnoreCaseAndOrigemMatricula(
            Long perfilEstudanteId, String diarioSuapLocal, OrigemMatriculaEnum origemMatricula);

    List<Matricula> findByPerfilEstudanteIdAndOrigemMatricula(
            Long perfilEstudanteId, OrigemMatriculaEnum origemMatricula);

    boolean existsByOfertaDisciplinaIdAndPerfilEstudanteId(Long ofertaDisciplinaId, Long perfilEstudanteId);

    boolean existsByOfertaDisciplinaIdAndPerfilEstudanteIdAndIdNot(
            Long ofertaDisciplinaId, Long perfilEstudanteId, Long id);
}

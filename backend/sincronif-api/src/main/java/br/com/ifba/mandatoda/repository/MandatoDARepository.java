package br.com.ifba.mandatoda.repository;

import br.com.ifba.mandatoda.entity.MandatoDA;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repositório Spring Data JPA para a entidade MandatoDA (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface MandatoDARepository extends JpaRepository<MandatoDA, Long> {

    Page<MandatoDA> findByCursoId(Long cursoId, Pageable pageable);

    Page<MandatoDA> findByPerfilEstudanteId(Long perfilEstudanteId, Pageable pageable);

    List<MandatoDA> findByPerfilEstudanteIdAndAtivoTrue(Long perfilEstudanteId);

    List<MandatoDA> findByPerfilEstudanteIdAndCursoIdAndAtivoTrue(Long perfilEstudanteId, Long cursoId);
}

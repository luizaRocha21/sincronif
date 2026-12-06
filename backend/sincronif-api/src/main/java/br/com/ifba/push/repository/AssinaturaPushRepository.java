package br.com.ifba.push.repository;

import br.com.ifba.push.entity.AssinaturaPush;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade AssinaturaPush (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface AssinaturaPushRepository extends JpaRepository<AssinaturaPush, Long> {

    Page<AssinaturaPush> findByUsuarioId(Long usuarioId, Pageable pageable);

    List<AssinaturaPush> findByUsuarioIdAndAtivaTrue(Long usuarioId);

    Optional<AssinaturaPush> findByEndpoint(String endpoint);

    boolean existsByEndpoint(String endpoint);

    boolean existsByEndpointAndIdNot(String endpoint, Long id);
}

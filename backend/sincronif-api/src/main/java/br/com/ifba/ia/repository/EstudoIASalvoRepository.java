package br.com.ifba.ia.repository;

import br.com.ifba.ia.entity.EstudoIASalvo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repositório JPA para {@link EstudoIASalvo} com consultas isoladas por {@code usuarioId}
 * e ordenação decrescente por data de criação (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface EstudoIASalvoRepository extends JpaRepository<EstudoIASalvo, Long> {

    List<EstudoIASalvo> findByUsuarioIdOrderByCriadoEmDesc(Long usuarioId);

    List<EstudoIASalvo> findByUsuarioIdAndTipoOrderByCriadoEmDesc(Long usuarioId, String tipo);

    Optional<EstudoIASalvo> findByIdAndUsuarioId(Long id, Long usuarioId);
}

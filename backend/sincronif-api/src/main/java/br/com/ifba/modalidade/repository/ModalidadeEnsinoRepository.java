package br.com.ifba.modalidade.repository;

import br.com.ifba.modalidade.entity.ModalidadeEnsino;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade ModalidadeEnsino (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface ModalidadeEnsinoRepository extends JpaRepository<ModalidadeEnsino, Long> {

    Optional<ModalidadeEnsino> findByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);

    Page<ModalidadeEnsino> findByAtiva(Boolean ativa, Pageable pageable);
}

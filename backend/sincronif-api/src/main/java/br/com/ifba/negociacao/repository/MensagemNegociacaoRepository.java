package br.com.ifba.negociacao.repository;

import br.com.ifba.negociacao.entity.MensagemNegociacao;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repositório Spring Data JPA para a entidade {@link MensagemNegociacao} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface MensagemNegociacaoRepository extends JpaRepository<MensagemNegociacao, Long> {

    Page<MensagemNegociacao> findByNegociacaoConflitoIdOrderByCriadoEmAsc(
            Long negociacaoConflitoId, Pageable pageable);

    List<MensagemNegociacao> findByNegociacaoConflitoIdOrderByCriadoEmAsc(Long negociacaoConflitoId);
}

package br.com.ifba.modalidade.service;

import br.com.ifba.modalidade.entity.ModalidadeEnsino;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Interface de contrato de serviço para operações de negócio da entidade ModalidadeEnsino (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface ModalidadeEnsinoIService {

    Page<ModalidadeEnsino> findAll(Pageable pageable);

    ModalidadeEnsino findById(Long id);

    ModalidadeEnsino save(ModalidadeEnsino modalidadeEnsino);

    ModalidadeEnsino update(ModalidadeEnsino modalidadeEnsino);

    void delete(Long id);
}

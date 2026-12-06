package br.com.ifba.matricula.service;

import br.com.ifba.matricula.entity.Matricula;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Contrato de serviço para regras de negócio da entidade Matricula e importação em lote CSV (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface MatriculaIService {

    Page<Matricula> findAll(Pageable pageable);

    Page<Matricula> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable);

    Page<Matricula> findByPerfilEstudanteId(Long perfilEstudanteId, Pageable pageable);

    Matricula findById(Long id);

    Matricula save(Matricula matricula);

    void update(Matricula matricula);

    void delete(Long id);

    ImportacaoLoteMatriculaResultado importarLoteCsv(String csvConteudo);
}

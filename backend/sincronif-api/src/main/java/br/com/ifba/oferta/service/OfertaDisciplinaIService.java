package br.com.ifba.oferta.service;

import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Contrato de serviço para regras de negócio da entidade OfertaDisciplina (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface OfertaDisciplinaIService {

    Page<OfertaDisciplina> findAll(Pageable pageable);

    Page<OfertaDisciplina> findByCursoId(Long cursoId, Pageable pageable);

    Page<OfertaDisciplina> findByPeriodoLetivoId(Long periodoLetivoId, Pageable pageable);

    OfertaDisciplina findById(Long id);

    OfertaDisciplina save(OfertaDisciplina ofertaDisciplina);

    void update(OfertaDisciplina ofertaDisciplina);

    void delete(Long id);

    GeracaoSessoesResultado gerarSessoes(Long ofertaId);

    Map<Long, Disciplina> buscarDisciplinasPorIds(Collection<Long> disciplinaIds);

    List<OfertaDisciplina> listarMinhasOfertasMatriculadas();
}

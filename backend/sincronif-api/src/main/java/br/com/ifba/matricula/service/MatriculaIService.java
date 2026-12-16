package br.com.ifba.matricula.service;

import br.com.ifba.matricula.dto.MinhaMatriculaResponseDto;
import br.com.ifba.matricula.entity.Matricula;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Contrato de serviço para regras de negócio da entidade Matricula e importação em lote CSV (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface MatriculaIService {

    Page<Matricula> findAll(Pageable pageable);

    Page<Matricula> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable);

    Page<Matricula> findByPerfilEstudanteId(Long perfilEstudanteId, Pageable pageable);

    List<MinhaMatriculaResponseDto> listarMinhasMatriculas();

    Map<Long, ResumoOfertaDisciplina> buscarResumoDisciplinasPorOfertaIds(Collection<Long> ofertaIds);

    Matricula findById(Long id);

    Matricula save(Matricula matricula);

    void update(Matricula matricula);

    void delete(Long id);

    ImportacaoLoteMatriculaResultado importarLoteCsv(String csvConteudo);

    record ResumoOfertaDisciplina(
            Long ofertaDisciplinaId,
            Long disciplinaId,
            String codigoDisciplina,
            String siglaDisciplina,
            String nomeDisciplina,
            String diarioSuap,
            String codigoOferta,
            Long cursoId,
            Long periodoLetivoId,
            String salaPadrao
    ) {
    }
}

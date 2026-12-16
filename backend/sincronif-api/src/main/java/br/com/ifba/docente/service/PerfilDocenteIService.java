package br.com.ifba.docente.service;

import br.com.ifba.docente.dto.DocenteResumoResponseDto;
import br.com.ifba.docente.entity.PerfilDocente;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Interface de contrato de serviço para operações de negócio da entidade PerfilDocente (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface PerfilDocenteIService {

    Page<PerfilDocente> findAll(Pageable pageable);

    List<DocenteResumoResponseDto> listarDocentesAtivosOrdenadosPorNome();

    Map<Long, String> buscarNomesUsuariosPorIds(Collection<Long> usuarioIds);

    Map<Long, br.com.ifba.usuario.entity.Usuario> buscarUsuariosPorIds(Collection<Long> usuarioIds);

    PerfilDocente findById(Long id);

    PerfilDocente findByUsuarioId(Long usuarioId);

    PerfilDocente save(PerfilDocente perfilDocente);

    PerfilDocente update(PerfilDocente perfilDocente);

    void delete(Long id);
}

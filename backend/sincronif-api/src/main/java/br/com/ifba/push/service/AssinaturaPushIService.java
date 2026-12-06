package br.com.ifba.push.service;

import br.com.ifba.push.entity.AssinaturaPush;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Contrato de serviço para regras de negócio da entidade AssinaturaPush (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface AssinaturaPushIService {

    Page<AssinaturaPush> findAll(Pageable pageable);

    Page<AssinaturaPush> findByUsuarioId(Long usuarioId, Pageable pageable);

    List<AssinaturaPush> findAtivasByUsuarioId(Long usuarioId);

    AssinaturaPush findById(Long id);

    AssinaturaPush save(AssinaturaPush assinaturaPush);

    void update(AssinaturaPush assinaturaPush);

    void delete(Long id);

    void registrarEnvio(Long assinaturaId);
}

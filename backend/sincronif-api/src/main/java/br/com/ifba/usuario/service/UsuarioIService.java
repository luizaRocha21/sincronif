package br.com.ifba.usuario.service;

import br.com.ifba.usuario.entity.Usuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Interface de contrato de serviço para operações de negócio da entidade Usuario (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface UsuarioIService {

    Page<Usuario> findAll(Pageable pageable);

    Usuario findById(Long id);

    Usuario save(Usuario usuario);

    Usuario update(Usuario usuario);

    void delete(Long id);
}

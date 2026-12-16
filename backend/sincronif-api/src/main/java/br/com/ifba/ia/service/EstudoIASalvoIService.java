package br.com.ifba.ia.service;

import br.com.ifba.ia.entity.EstudoIASalvo;

import java.util.List;

/**
 * Interface de contrato de serviço para persistência, listagem e exclusão de resumos ancorados
 * e simulados interativos salvos pelo usuário autenticado (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface EstudoIASalvoIService {

    /**
     * Salva um resumo ancorado ou simulado interativo vinculado exclusivamente ao usuário autenticado.
     *
     * @param estudo Entidade preenchida a partir do DTO de requisição.
     * @param usuarioAutenticadoId Identificador do usuário autenticado via JWT.
     * @return Entidade {@link EstudoIASalvo} persistida.
     */
    EstudoIASalvo salvar(EstudoIASalvo estudo, Long usuarioAutenticadoId);

    /**
     * Lista os estudos salvos do usuário autenticado ordenados do mais recente para o mais antigo,
     * com filtro opcional por tipo ({@code RESUMO} ou {@code SIMULADO}).
     *
     * @param usuarioAutenticadoId Identificador do usuário autenticado via JWT.
     * @param tipo Filtro opcional ({@code RESUMO} ou {@code SIMULADO}).
     * @return Lista ordenada de estudos salvos do usuário.
     */
    List<EstudoIASalvo> listarPorUsuario(Long usuarioAutenticadoId, String tipo);

    /**
     * Exclui um estudo salvo validando obrigatoriamente que pertence ao usuário autenticado.
     *
     * @param id Identificador do estudo salvo.
     * @param usuarioAutenticadoId Identificador do usuário autenticado via JWT.
     */
    void excluir(Long id, Long usuarioAutenticadoId);
}

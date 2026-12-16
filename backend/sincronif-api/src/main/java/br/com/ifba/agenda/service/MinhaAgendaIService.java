package br.com.ifba.agenda.service;

import br.com.ifba.agenda.dto.MinhaAgendaMesResponseDto;

/**
 * Contrato de serviço para consulta da Minha Agenda mensal autenticada do SincronIF (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface MinhaAgendaIService {

    /**
     * Consulta os itens da Minha Agenda do usuário autenticado no mês/ano informados,
     * aplicando isolamento estrito por curso, modalidade e matrículas ativas quando o
     * usuário possuir perfil de estudante.
     *
     * @param usuarioAutenticadoId Identificador do usuário autenticado via JWT.
     * @param ano Ano de referência opcional (padrão: ano corrente).
     * @param mes Mês de referência opcional (padrão: mês corrente).
     * @param cursoCodigo Sigla ou código opcional de curso (aplicável apenas a perfis não estudantis).
     * @return Envelope mensal da Minha Agenda com cursos e eventos autorizados.
     */
    MinhaAgendaMesResponseDto consultarMinhaAgendaMes(
            Long usuarioAutenticadoId,
            Integer ano,
            Integer mes,
            String cursoCodigo
    );
}

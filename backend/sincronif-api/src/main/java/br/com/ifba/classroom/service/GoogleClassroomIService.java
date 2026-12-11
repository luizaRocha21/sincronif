package br.com.ifba.classroom.service;

import br.com.ifba.classroom.entity.ClassroomAtividade;
import br.com.ifba.classroom.entity.ClassroomTurma;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Contrato de serviço para sincronização e consulta das turmas e atividades individuais
 * do Google Classroom vinculadas ao usuário autenticado (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface GoogleClassroomIService {

    /**
     * Sincroniza as turmas ativas, atividades, submissões e materiais do Google Classroom
     * para o usuário autenticado, realizando upsert sem duplicação de registros.
     *
     * @param usuarioAutenticadoId Identificador do usuário logado.
     * @param accessToken Credencial de acesso Google informada pelo cliente.
     * @return Resultado consolidado com turmas, contagem de pendências e atividades atualizadas.
     */
    ResultadoSincronizacao sincronizar(Long usuarioAutenticadoId, String accessToken);

    /**
     * Lista as matérias sincronizadas do usuário autenticado acompanhadas da contagem
     * de atividades pendentes por turma.
     *
     * @param usuarioAutenticadoId Identificador do usuário logado.
     * @return Lista de turmas com contagem de pendências.
     */
    List<TurmaComPendencias> listarTurmas(Long usuarioAutenticadoId);

    /**
     * Lista as atividades sincronizadas do usuário autenticado com filtros opcionais
     * por {@code turmaId} e {@code status} ({@code PENDENTE} ou {@code ENTREGUE}),
     * ordenadas pela data de entrega mais próxima primeiro.
     *
     * @param usuarioAutenticadoId Identificador do usuário logado.
     * @param turmaId Filtro opcional por turma sincronizada.
     * @param status Filtro opcional por status ({@code PENDENTE} ou {@code ENTREGUE}).
     * @return Resultado contendo atividades ordenadas e mapa de nomes das turmas do usuário.
     */
    ListaAtividadesResultado listarAtividades(Long usuarioAutenticadoId, Long turmaId, String status);

    /**
     * Representação imutável de uma turma sincronizada e seu total de atividades pendentes.
     */
    record TurmaComPendencias(
            ClassroomTurma turma,
            long atividadesPendentes
    ) {
    }

    /**
     * Resultado imutável da listagem de atividades com mapa de nomes das turmas.
     */
    record ListaAtividadesResultado(
            List<ClassroomAtividade> atividades,
            Map<Long, String> nomesPorTurmaId
    ) {
    }

    /**
     * Resultado consolidado retornado após a sincronização completa do Google Classroom.
     */
    record ResultadoSincronizacao(
            OffsetDateTime sincronizadoEm,
            List<TurmaComPendencias> turmas,
            List<ClassroomAtividade> atividades,
            Map<Long, String> nomesPorTurmaId,
            long totalPendentes
    ) {
    }
}

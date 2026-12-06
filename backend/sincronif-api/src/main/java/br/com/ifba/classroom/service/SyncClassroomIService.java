package br.com.ifba.classroom.service;

import br.com.ifba.classroom.dto.SyncClassroomExtensaoRequestDto;
import br.com.ifba.classroom.dto.SyncClassroomOAuthRequestDto;
import br.com.ifba.client.ClassroomCourseDto;

import java.util.List;

/**
 * Interface de contrato de serviço para sincronização de materiais do Google Classroom
 * via API OAuth ({@code ClassroomWebClient}) e via extensão do navegador, com deduplicação
 * por {@code (oferta_disciplina_id, external_activity_id)} e indexação única de embeddings
 * por oferta de disciplina (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface SyncClassroomIService {

    /**
     * Lista turmas ativas do Google Classroom acessíveis pelo token OAuth do usuário.
     *
     * @param googleAccessToken Token OAuth 2.0 Bearer do Google Classroom.
     * @param courseStates Filtro opcional de estado (ex.: ACTIVE).
     * @param pageSize Tamanho da página (1 a 100).
     * @return Lista de turmas do Google Classroom.
     */
    List<ClassroomCourseDto> listarCursosOAuth(
            String googleAccessToken,
            String courseStates,
            Integer pageSize);

    /**
     * Sincroniza atividades, avisos e materiais de apoio de uma oferta via Google Classroom API (OAuth),
     * deduplicando por {@code (oferta_disciplina_id, external_activity_id)} e indexando embeddings
     * uma única vez por oferta.
     *
     * @param request Parâmetros da oferta e turma Classroom.
     * @param googleAccessToken Token OAuth 2.0 Bearer do Google Classroom.
     * @param usuarioAutenticadoId Identificador do usuário autenticado via JWT.
     * @return Resultado consolidado da sincronização.
     */
    SyncClassroomResultado sincronizarViaOAuth(
            SyncClassroomOAuthRequestDto request,
            String googleAccessToken,
            Long usuarioAutenticadoId);

    /**
     * Sincroniza itens enviados pela extensão do navegador ({@code POST /classroom/extensao/sincronizar}),
     * deduplicando por {@code (oferta_disciplina_id, external_activity_id)} e indexando embeddings
     * uma única vez por oferta de disciplina.
     *
     * @param request Payload validado enviado pela extensão.
     * @param usuarioAutenticadoId Identificador do usuário autenticado via JWT.
     * @return Resultado consolidado da sincronização.
     */
    SyncClassroomResultado sincronizarViaExtensao(
            SyncClassroomExtensaoRequestDto request,
            Long usuarioAutenticadoId);
}

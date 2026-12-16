package br.com.ifba.evento.service;

import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;

/**
 * Contrato de serviço para regras de negócio de {@link EventoAcademico} nas Camadas 1 a 3,
 * incluindo controle de escrita por perfil/MandatoDA, propagação automática para Camada 2B,
 * soft delete e extensão de prova com notificação Web Push (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface EventoAcademicoIService {

    Page<EventoAcademico> findAll(Pageable pageable);

    Page<EventoAcademico> findByCursoId(Long cursoId, Pageable pageable);

    Page<EventoAcademico> findByCamada(CamadaEventoEnum camada, Pageable pageable);

    Page<EventoAcademico> findByCursoIdAndCamada(Long cursoId, CamadaEventoEnum camada, Pageable pageable);

    Page<EventoAcademico> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable);

    Page<EventoAcademico> findCamada2B(
            Long cursoId, LocalDate dataInicio, LocalDate dataFim, Pageable pageable);

    EventoAcademico findById(Long id);

    EventoAcademico save(EventoAcademico evento, Long usuarioAutenticadoId);

    void update(EventoAcademico evento, Long usuarioAutenticadoId);

    void delete(Long id, Long usuarioAutenticadoId);

    ExtensaoProvaResultado estenderProva(
            Long id, Integer minutosExtensao, String justificativa, Long usuarioAutenticadoId);

    java.util.Set<Long> resolverOfertasDoDocenteAutenticado();
}

package br.com.ifba.evento.repository;

import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade {@link EventoAcademico} com suporte a
 * soft delete ({@code excluidoEm}) e consultas da Camada 2B com propagação automática
 * de provas presenciais e eventos com {@code impactaOutrosHorarios = true} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface EventoAcademicoRepository extends JpaRepository<EventoAcademico, Long> {

    Page<EventoAcademico> findByExcluidoEmIsNull(Pageable pageable);

    Page<EventoAcademico> findByCursoIdAndExcluidoEmIsNull(Long cursoId, Pageable pageable);

    Page<EventoAcademico> findByCamadaAndExcluidoEmIsNull(CamadaEventoEnum camada, Pageable pageable);

    Page<EventoAcademico> findByCursoIdAndCamadaAndExcluidoEmIsNull(
            Long cursoId, CamadaEventoEnum camada, Pageable pageable);

    Page<EventoAcademico> findByOfertaDisciplinaIdAndExcluidoEmIsNull(
            Long ofertaDisciplinaId, Pageable pageable);

    Optional<EventoAcademico> findByIdAndExcluidoEmIsNull(Long id);

    List<EventoAcademico> findByDataEventoAndExcluidoEmIsNull(LocalDate dataEvento);

    List<EventoAcademico> findByDataEventoBetweenAndExcluidoEmIsNull(
            LocalDate dataInicio, LocalDate dataFim);

    List<EventoAcademico> findByOfertaDisciplinaIdAndTipoEventoAndExcluidoEmIsNullOrderByDataEventoAsc(
            Long ofertaDisciplinaId, TipoEventoAcademicoEnum tipoEvento);

    List<EventoAcademico> findByOfertaDisciplinaIdAndExcluidoEmIsNullOrderByDataEventoAsc(
            Long ofertaDisciplinaId);

    List<EventoAcademico> findByCursoIdAndTipoEventoAndDataEventoBetweenAndExcluidoEmIsNullOrderByDataEventoAsc(
            Long cursoId, TipoEventoAcademicoEnum tipoEvento, LocalDate dataInicio, LocalDate dataFim);

    /**
     * Consulta da Camada 2B de um curso específico incluindo automaticamente eventos
     * nativos de {@code GERAL_CURSO}, eventos conjuntos do DA ({@code EVENTO_ESTUDANTIL} sem curso)
     * e eventos da Camada 3 ({@code DISCIPLINA}) que sejam {@code PROVA_PRESENCIAL}
     * ou possuam {@code impactaOutrosHorarios = true}.
     */
    @Query("""
            SELECT e FROM EventoAcademico e
            WHERE e.excluidoEm IS NULL
              AND (
                  (
                      e.cursoId = :cursoId
                      AND (
                          e.camada = br.com.ifba.infrastructure.enums.CamadaEventoEnum.GERAL_CURSO
                          OR (
                              e.camada = br.com.ifba.infrastructure.enums.CamadaEventoEnum.DISCIPLINA
                              AND (
                                  e.tipoEvento = br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum.PROVA_PRESENCIAL
                                  OR e.impactaOutrosHorarios = true
                              )
                          )
                      )
                  )
                  OR (
                      e.cursoId IS NULL
                      AND e.camada = br.com.ifba.infrastructure.enums.CamadaEventoEnum.GERAL_CURSO
                      AND e.tipoEvento = br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL
                  )
              )
            """)
    Page<EventoAcademico> findCamada2BByCursoId(
            @Param("cursoId") Long cursoId,
            Pageable pageable);

    /**
     * Consulta da Camada 2B de um curso em um intervalo de datas, incluindo eventos conjuntos do DA
     * ({@code EVENTO_ESTUDANTIL} sem curso) e propagação automática de provas presenciais e eventos
     * com {@code impactaOutrosHorarios = true}.
     */
    @Query("""
            SELECT e FROM EventoAcademico e
            WHERE e.excluidoEm IS NULL
              AND e.dataEvento >= :dataInicio
              AND e.dataEvento <= :dataFim
              AND (
                  (
                      e.cursoId = :cursoId
                      AND (
                          e.camada = br.com.ifba.infrastructure.enums.CamadaEventoEnum.GERAL_CURSO
                          OR (
                              e.camada = br.com.ifba.infrastructure.enums.CamadaEventoEnum.DISCIPLINA
                              AND (
                                  e.tipoEvento = br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum.PROVA_PRESENCIAL
                                  OR e.impactaOutrosHorarios = true
                              )
                          )
                      )
                  )
                  OR (
                      e.cursoId IS NULL
                      AND e.camada = br.com.ifba.infrastructure.enums.CamadaEventoEnum.GERAL_CURSO
                      AND e.tipoEvento = br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL
                  )
              )
            """)
    Page<EventoAcademico> findCamada2BByCursoIdAndPeriodo(
            @Param("cursoId") Long cursoId,
            @Param("dataInicio") LocalDate dataInicio,
            @Param("dataFim") LocalDate dataFim,
            Pageable pageable);

    /**
     * Consulta da Camada 2B multi-curso com propagação automática de provas presenciais
     * e eventos com {@code impactaOutrosHorarios = true}.
     */
    @Query("""
            SELECT e FROM EventoAcademico e
            WHERE e.excluidoEm IS NULL
              AND (
                  e.camada = br.com.ifba.infrastructure.enums.CamadaEventoEnum.GERAL_CURSO
                  OR (
                      e.camada = br.com.ifba.infrastructure.enums.CamadaEventoEnum.DISCIPLINA
                      AND (
                          e.tipoEvento = br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum.PROVA_PRESENCIAL
                          OR e.impactaOutrosHorarios = true
                      )
                  )
              )
            """)
    Page<EventoAcademico> findCamada2BAll(Pageable pageable);

    /**
     * Consulta da Camada 2B multi-curso em um intervalo de datas, com propagação automática.
     */
    @Query("""
            SELECT e FROM EventoAcademico e
            WHERE e.excluidoEm IS NULL
              AND e.dataEvento >= :dataInicio
              AND e.dataEvento <= :dataFim
              AND (
                  e.camada = br.com.ifba.infrastructure.enums.CamadaEventoEnum.GERAL_CURSO
                  OR (
                      e.camada = br.com.ifba.infrastructure.enums.CamadaEventoEnum.DISCIPLINA
                      AND (
                          e.tipoEvento = br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum.PROVA_PRESENCIAL
                          OR e.impactaOutrosHorarios = true
                      )
                  )
              )
            """)
    Page<EventoAcademico> findCamada2BAllByPeriodo(
            @Param("dataInicio") LocalDate dataInicio,
            @Param("dataFim") LocalDate dataFim,
            Pageable pageable);
}

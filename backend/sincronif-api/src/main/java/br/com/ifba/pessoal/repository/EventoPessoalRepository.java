package br.com.ifba.pessoal.repository;

import br.com.ifba.infrastructure.enums.CategoriaEventoPessoalEnum;
import br.com.ifba.pessoal.entity.EventoPessoal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para {@link EventoPessoal}, com todas as consultas
 * estritamente isoladas por {@code usuarioId} (Camada 4 - padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface EventoPessoalRepository extends JpaRepository<EventoPessoal, Long> {

    Page<EventoPessoal> findByUsuarioId(Long usuarioId, Pageable pageable);

    Page<EventoPessoal> findByUsuarioIdAndCategoria(
            Long usuarioId, CategoriaEventoPessoalEnum categoria, Pageable pageable);

    Page<EventoPessoal> findByUsuarioIdAndDataEventoBetween(
            Long usuarioId, LocalDate dataInicio, LocalDate dataFim, Pageable pageable);

    Page<EventoPessoal> findByUsuarioIdAndCategoriaAndDataEventoBetween(
            Long usuarioId,
            CategoriaEventoPessoalEnum categoria,
            LocalDate dataInicio,
            LocalDate dataFim,
            Pageable pageable);

    Optional<EventoPessoal> findByIdAndUsuarioId(Long id, Long usuarioId);

    Optional<EventoPessoal> findByUsuarioIdAndPeriodoLetivoIdAndCodigoMarcoTcc(
            Long usuarioId, Long periodoLetivoId, String codigoMarcoTcc);

    List<EventoPessoal> findByUsuarioIdAndCategoriaIn(
            Long usuarioId, Collection<CategoriaEventoPessoalEnum> categorias);

    List<EventoPessoal> findByUsuarioIdOrderByDataEventoAscHoraInicioAsc(Long usuarioId);

    List<EventoPessoal> findByUsuarioIdAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
            Long usuarioId, LocalDate dataInicio, LocalDate dataFim);

    List<EventoPessoal> findByUsuarioIdAndCategoriaAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
            Long usuarioId,
            CategoriaEventoPessoalEnum categoria,
            LocalDate dataInicio,
            LocalDate dataFim);

    List<EventoPessoal> findByUsuarioIdAndCategoriaAndGeradoPorIaTrueAndConcluidoFalseAndDataEventoBetween(
            Long usuarioId,
            CategoriaEventoPessoalEnum categoria,
            LocalDate dataInicio,
            LocalDate dataFim);

    List<EventoPessoal> findByUsuarioIdAndDataEventoAndConcluidoFalse(
            Long usuarioId, LocalDate dataEvento);

    List<EventoPessoal> findByUsuarioIdAndDataEventoBetweenAndConcluidoFalse(
            Long usuarioId, LocalDate dataInicio, LocalDate dataFim);
}

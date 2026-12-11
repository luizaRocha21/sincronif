package br.com.ifba.classroom.repository;

import br.com.ifba.classroom.entity.ClassroomTurma;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repositório JPA para {@link ClassroomTurma} com consultas isoladas por usuário autenticado
 * e suporte a upsert idempotente por {@code (usuario_id, google_course_id)} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface ClassroomTurmaRepository extends JpaRepository<ClassroomTurma, Long> {

    List<ClassroomTurma> findByUsuarioIdOrderByNomeAsc(Long usuarioId);

    Optional<ClassroomTurma> findByUsuarioIdAndGoogleCourseId(Long usuarioId, String googleCourseId);

    Optional<ClassroomTurma> findByIdAndUsuarioId(Long id, Long usuarioId);
}

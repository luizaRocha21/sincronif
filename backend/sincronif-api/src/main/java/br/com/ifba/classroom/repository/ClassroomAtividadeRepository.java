package br.com.ifba.classroom.repository;

import br.com.ifba.classroom.entity.ClassroomAtividade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repositório JPA para {@link ClassroomAtividade} com consultas parametrizadas por usuário,
 * contagem agrupada de atividades pendentes por turma e ordenação pela data de entrega mais
 * próxima primeiro (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface ClassroomAtividadeRepository extends JpaRepository<ClassroomAtividade, Long> {

    Optional<ClassroomAtividade> findByUsuarioIdAndGoogleCourseIdAndGoogleCourseworkId(
            Long usuarioId,
            String googleCourseId,
            String googleCourseworkId);

    long countByUsuarioIdAndTurmaIdAndStatusEntrega(Long usuarioId, Long turmaId, String statusEntrega);

    @Query("""
            SELECT a.turmaId, COUNT(a.id)
            FROM ClassroomAtividade a
            WHERE a.usuarioId = :usuarioId
              AND a.statusEntrega = :statusEntrega
            GROUP BY a.turmaId
            """)
    List<Object[]> contarPorTurmaEStatus(
            @Param("usuarioId") Long usuarioId,
            @Param("statusEntrega") String statusEntrega);

    @Query("""
            SELECT a
            FROM ClassroomAtividade a
            WHERE a.usuarioId = :usuarioId
            ORDER BY CASE WHEN a.dataEntrega IS NULL THEN 1 ELSE 0 END ASC,
                     a.dataEntrega ASC,
                     a.atualizadoEm DESC
            """)
    List<ClassroomAtividade> listarPorUsuarioOrdenadas(@Param("usuarioId") Long usuarioId);

    @Query("""
            SELECT a
            FROM ClassroomAtividade a
            WHERE a.usuarioId = :usuarioId
              AND a.turmaId = :turmaId
            ORDER BY CASE WHEN a.dataEntrega IS NULL THEN 1 ELSE 0 END ASC,
                     a.dataEntrega ASC,
                     a.atualizadoEm DESC
            """)
    List<ClassroomAtividade> listarPorUsuarioETurmaOrdenadas(
            @Param("usuarioId") Long usuarioId,
            @Param("turmaId") Long turmaId);

    @Query("""
            SELECT a
            FROM ClassroomAtividade a
            WHERE a.usuarioId = :usuarioId
              AND a.statusEntrega = :statusEntrega
            ORDER BY CASE WHEN a.dataEntrega IS NULL THEN 1 ELSE 0 END ASC,
                     a.dataEntrega ASC,
                     a.atualizadoEm DESC
            """)
    List<ClassroomAtividade> listarPorUsuarioEStatusOrdenadas(
            @Param("usuarioId") Long usuarioId,
            @Param("statusEntrega") String statusEntrega);

    @Query("""
            SELECT a
            FROM ClassroomAtividade a
            WHERE a.usuarioId = :usuarioId
              AND a.turmaId = :turmaId
              AND a.statusEntrega = :statusEntrega
            ORDER BY CASE WHEN a.dataEntrega IS NULL THEN 1 ELSE 0 END ASC,
                     a.dataEntrega ASC,
                     a.atualizadoEm DESC
            """)
    List<ClassroomAtividade> listarPorUsuarioTurmaEStatusOrdenadas(
            @Param("usuarioId") Long usuarioId,
            @Param("turmaId") Long turmaId,
            @Param("statusEntrega") String statusEntrega);

    @Query("""
            SELECT a
            FROM ClassroomAtividade a
            WHERE a.usuarioId = :usuarioId
              AND a.dataEntrega IS NOT NULL
            ORDER BY a.dataEntrega ASC,
                     a.atualizadoEm DESC
            """)
    List<ClassroomAtividade> listarComDataEntregaPorUsuario(@Param("usuarioId") Long usuarioId);

    @Query("""
            SELECT a
            FROM ClassroomAtividade a
            WHERE a.usuarioId = :usuarioId
              AND a.dataEntrega IS NOT NULL
              AND a.dataEntrega >= :inicioPeriodo
              AND a.dataEntrega <= :fimPeriodo
            ORDER BY a.dataEntrega ASC,
                     a.atualizadoEm DESC
            """)
    List<ClassroomAtividade> listarComDataEntregaPorUsuarioNoPeriodo(
            @Param("usuarioId") Long usuarioId,
            @Param("inicioPeriodo") OffsetDateTime inicioPeriodo,
            @Param("fimPeriodo") OffsetDateTime fimPeriodo);
}

package com.oes.onlineexamsystem.academic.repository;

import com.oes.onlineexamsystem.academic.entity.CourseOffering;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CourseOfferingRepository extends JpaRepository<CourseOffering, Long> {
    List<CourseOffering> findBySemesterId(Long semesterId);
    List<CourseOffering> findByProgramId(Long programId);
    List<CourseOffering> findByInstructorId(Long instructorId);
    List<CourseOffering> findByCourseId(Long courseId);
    Optional<CourseOffering> findByCourseIdAndSemesterIdAndSection(Long courseId, Long semesterId, String section);
    boolean existsByCourseIdAndSemesterIdAndSection(Long courseId, Long semesterId, String section);

    @Query("""
            SELECT DISTINCT co FROM CourseOffering co
            WHERE (:programId IS NULL
                   OR co.program.id = :programId
                   OR (co.program IS NULL AND EXISTS (
                       SELECT e FROM Enrollment e
                       WHERE e.courseOffering = co AND e.student.program.id = :programId
                   )))
              AND (:semesterId IS NULL OR co.semester.id = :semesterId)
            """)
    List<CourseOffering> findScopedOfferings(
            @Param("programId") Long programId,
            @Param("semesterId") Long semesterId
    );
}

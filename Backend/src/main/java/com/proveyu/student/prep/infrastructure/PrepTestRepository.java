package com.proveyu.student.prep.infrastructure;

import com.proveyu.student.prep.domain.PrepTest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PrepTestRepository extends JpaRepository<PrepTest, UUID> {
    /** Platform tests (uploaded by the ProveYu admin). */
    List<PrepTest> findAllByCollegeIdIsNullOrderByCreatedAtDesc();

    List<PrepTest> findAllByCollegeIdOrderByCreatedAtDesc(UUID collegeId);

    Optional<PrepTest> findByIdAndCollegeId(UUID id, UUID collegeId);

    List<PrepTest> findAllByPublishedTrueOrderByCreatedAtDesc();

    List<PrepTest> findAllByPublishedTrueAndLevelOrderNotNullOrderByLevelOrderAsc();

    /** The proctoring choices of one test, without loading its (large) definition: read on every proctoring event. */
    @Query("select t.proctorCamera as camera, t.proctorVoice as voice, t.proctorTabSwitch as tabSwitch, t.proctorScreen as screen, "
            + "t.proctorFullscreen as fullscreen, t.maxTabWarnings as maxTabWarnings, t.maxAiWarnings as maxAiWarnings from PrepTest t where t.id = :id")
    Optional<ProctorOptions> proctorOptions(@Param("id") UUID id);

    interface ProctorOptions {
        boolean getCamera();
        boolean getVoice();
        boolean getTabSwitch();
        boolean getScreen();
        boolean getFullscreen();
        Integer getMaxTabWarnings();
        Integer getMaxAiWarnings();
    }

    /** Published exams whose window has started and whose students were not told yet. */
    List<PrepTest> findAllByModeAndPublishedTrueAndLiveNotifiedAtIsNullAndStartsAtLessThanEqualAndEndsAtGreaterThan(String mode, java.time.Instant start, java.time.Instant end);
}

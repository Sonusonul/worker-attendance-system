package hrms.repository;

import hrms.entity.AttendanceLog;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface AttendanceLogRepository extends JpaRepository<AttendanceLog, Long> {

    Optional<AttendanceLog> findByWorkerIdAndClockOutTimeIsNull(Long workerId);

    boolean existsByWorkerIdAndClockOutTimeIsNull(Long workerId);

    @EntityGraph(attributePaths = {"worker", "site"})
    @Query("""
        select a from AttendanceLog a
        where a.worker.id = :workerId
        and a.clockInTime between :from and :to
        order by a.clockInTime desc
    """)
    Page<AttendanceLog> findWorkerLogs(
        @Param("workerId") Long workerId,
        @Param("from") Instant from,
        @Param("to") Instant to,
        Pageable pageable
    );
}

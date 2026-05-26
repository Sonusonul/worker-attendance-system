package hrms.repository;

import hrms.entity.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface OvertimeEntryRepository extends JpaRepository<OvertimeEntry, Long> {

    @Query("""
        select coalesce(sum(o.overtimeHours), 0)
        from OvertimeEntry o
        where o.worker.id = :workerId
        and o.date between :start and :end
    """)
    BigDecimal monthlyOvertimeHours(
        @Param("workerId") Long workerId,
        @Param("start") LocalDate start,
        @Param("end") LocalDate end
    );

    List<OvertimeEntry> findByWorkerIdAndDateBetween(Long workerId, LocalDate start, LocalDate end);

    List<OvertimeEntry> findByWorkerIdAndDateBetweenAndSettlementStatus(
        Long workerId,
        LocalDate start,
        LocalDate end,
        SettlementStatus status
    );
}

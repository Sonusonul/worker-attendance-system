package hrms.dto;


import java.math.BigDecimal;
import java.time.Instant;

public record AttendanceLogResponse(
    Long id,
    Long workerId,
    String workerName,
    Long siteId,
    String siteName,
    Instant clockInTime,
    Instant clockOutTime,
    BigDecimal totalHoursWorked,
    BigDecimal overtimeHours,
    boolean flagged
) {
}

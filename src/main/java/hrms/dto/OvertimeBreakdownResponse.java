package hrms.dto;


import java.math.BigDecimal;
import java.time.LocalDate;

public record OvertimeBreakdownResponse(
    LocalDate date,
    BigDecimal overtimeHours,
    BigDecimal amount,
    String settlementStatus
) {
}

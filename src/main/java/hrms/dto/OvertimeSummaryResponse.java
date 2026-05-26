package hrms.dto;


import java.math.BigDecimal;
import java.util.List;

public record OvertimeSummaryResponse(
    Long workerId,
    String month,
    BigDecimal totalOvertimeHours,
    BigDecimal totalPayoutAmount,
    List<OvertimeBreakdownResponse> breakdown
) {
}

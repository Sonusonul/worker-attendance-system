package hrms.dto;

import java.math.BigDecimal;

public record SettlementResponse(
    Long workerId,
    String month,
    BigDecimal settledAmount,
    String status
) {
}

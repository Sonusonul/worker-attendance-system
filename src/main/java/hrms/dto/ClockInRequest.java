package hrms.dto;



public record ClockInRequest(
    Long workerId,
    Long siteId
) {
}

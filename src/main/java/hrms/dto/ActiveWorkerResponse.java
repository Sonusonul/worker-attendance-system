package hrms.dto;


import java.time.Instant;

public record ActiveWorkerResponse(
    Long workerId,
    String workerName,
    Long siteId,
    String siteName,
    Instant clockInTime
) {
}

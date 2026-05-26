package hrms.service;


import hrms.dto.*;
import hrms.entity.*;
import hrms.exception.ApiException;
import hrms.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AttendanceService {

    private static final BigDecimal STANDARD_SHIFT_HOURS = BigDecimal.valueOf(8);
    private static final BigDecimal MAX_SHIFT_HOURS = BigDecimal.valueOf(16);
    private static final BigDecimal MONTHLY_OT_CAP = BigDecimal.valueOf(60);

    private final WorkerRepository workerRepository;
    private final SiteRepository siteRepository;
    private final AttendanceLogRepository attendanceLogRepository;
    private final OvertimeEntryRepository overtimeEntryRepository;
    private final RedisTemplate<String, ActiveWorkerResponse> redisTemplate;

    @Transactional
    public AttendanceLogResponse clockIn(ClockInRequest request) {
        Worker worker = workerRepository.findById(request.workerId())
            .orElseThrow(() -> new ApiException(
                "WORKER_NOT_FOUND",
                "Worker not found",
                HttpStatus.NOT_FOUND
            ));

        if (!worker.isActive()) {
            throw new ApiException(
                "WORKER_INACTIVE",
                "Worker is inactive",
                HttpStatus.BAD_REQUEST
            );
        }

        Site site = siteRepository.findById(request.siteId())
            .orElseThrow(() -> new ApiException(
                "SITE_NOT_FOUND",
                "Site not found",
                HttpStatus.NOT_FOUND
            ));

        if (!site.isActive()) {
            throw new ApiException(
                "SITE_INACTIVE",
                "Site is inactive",
                HttpStatus.BAD_REQUEST
            );
        }

        if (attendanceLogRepository.existsByWorkerIdAndClockOutTimeIsNull(worker.getId())) {
            throw new ApiException(
                "DUPLICATE_CLOCK_IN",
                "Worker is already clocked in at Site: " + site.getSiteName(),
                HttpStatus.CONFLICT
            );
        }

        Instant now = Instant.now();

        AttendanceLog attendanceLog = AttendanceLog.builder()
            .worker(worker)
            .site(site)
            .clockInTime(now)
            .flagged(false)
            .build();

        AttendanceLog savedLog = attendanceLogRepository.save(attendanceLog);

        ActiveWorkerResponse activeWorkerResponse = new ActiveWorkerResponse(
            worker.getId(),
            worker.getName(),
            site.getId(),
            site.getSiteName(),
            now
        );

        redisTemplate.opsForValue().set(
            activeWorkerKey(worker.getId()),
            activeWorkerResponse,
            16,
            TimeUnit.HOURS
        );

        return toAttendanceLogResponse(savedLog);
    }

    @Transactional
    public AttendanceLogResponse clockOut(ClockOutRequest request) {
        AttendanceLog attendanceLog =
            attendanceLogRepository.findByWorkerIdAndClockOutTimeIsNull(request.workerId())
                .orElseThrow(() -> new ApiException(
                    "NO_ACTIVE_ATTENDANCE",
                    "Worker is not currently clocked in",
                    HttpStatus.BAD_REQUEST
                ));

        Instant clockOutTime = Instant.now();

        BigDecimal totalHoursWorked = calculateHours(
            attendanceLog.getClockInTime(),
            clockOutTime
        );

        BigDecimal rawOvertimeHours = totalHoursWorked
            .subtract(STANDARD_SHIFT_HOURS)
            .max(BigDecimal.ZERO);

        BigDecimal cappedOvertimeHours = applyMonthlyOvertimeCap(
            attendanceLog.getWorker().getId(),
            clockOutTime,
            rawOvertimeHours
        );

        attendanceLog.setClockOutTime(clockOutTime);
        attendanceLog.setTotalHoursWorked(totalHoursWorked);
        attendanceLog.setOvertimeHours(cappedOvertimeHours);
        attendanceLog.setFlagged(totalHoursWorked.compareTo(MAX_SHIFT_HOURS) > 0);

        AttendanceLog savedLog = attendanceLogRepository.save(attendanceLog);

        if (cappedOvertimeHours.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal amount = calculateOvertimeAmount(
                attendanceLog.getWorker().getDailyWageRate(),
                cappedOvertimeHours
            );

            OvertimeEntry overtimeEntry = OvertimeEntry.builder()
                .worker(attendanceLog.getWorker())
                .attendanceLog(attendanceLog)
                .date(LocalDate.now())
                .overtimeHours(cappedOvertimeHours)
                .overtimeRateApplied(attendanceLog.getWorker().getDailyWageRate())
                .amount(amount)
                .settlementStatus(SettlementStatus.PENDING)
                .build();

            overtimeEntryRepository.save(overtimeEntry);
        }

        redisTemplate.delete(activeWorkerKey(request.workerId()));

        return toAttendanceLogResponse(savedLog);
    }

    public List<ActiveWorkerResponse> getActiveWorkers() {

        try {

            Set<String> keys = redisTemplate.keys("active-worker:*");

            if (keys == null || keys.isEmpty()) {
                return List.of();
            }

            return keys.stream()
                .map(key -> redisTemplate.opsForValue().get(key))
                .filter(Objects::nonNull)
                .toList();

        } catch (Exception e) {

            System.out.println("Redis not running. Returning empty list.");

            return List.of();
        }
    }

    public PageResponse<AttendanceLogResponse> getLogs(
        Long workerId,
        LocalDate from,
        LocalDate to,
        Pageable pageable
    ) {
        Instant fromInstant = from
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant();

        Instant toInstant = to
            .plusDays(1)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant();

        Page<AttendanceLogResponse> page =
            attendanceLogRepository.findWorkerLogs(
                    workerId,
                    fromInstant,
                    toInstant,
                    pageable
                )
                .map(this::toAttendanceLogResponse);

        return new PageResponse<>(
            page.getContent(),
            page.getTotalElements(),
            page.getTotalPages(),
            page.getNumber()
        );
    }

    private BigDecimal applyMonthlyOvertimeCap(
        Long workerId,
        Instant clockOutTime,
        BigDecimal rawOvertimeHours
    ) {
        YearMonth yearMonth = YearMonth.from(
            LocalDateTime.ofInstant(
                clockOutTime,
                ZoneId.systemDefault()
            )
        );

        LocalDate start = yearMonth.atDay(1);
        LocalDate end = yearMonth.atEndOfMonth();

        BigDecimal alreadyUsedHours =
            overtimeEntryRepository.monthlyOvertimeHours(
                workerId,
                start,
                end
            );

        BigDecimal remainingHours = MONTHLY_OT_CAP
            .subtract(alreadyUsedHours)
            .max(BigDecimal.ZERO);

        return rawOvertimeHours.min(remainingHours);
    }

    private BigDecimal calculateHours(
        Instant clockInTime,
        Instant clockOutTime
    ) {
        long minutes = Duration
            .between(clockInTime, clockOutTime)
            .toMinutes();

        return BigDecimal.valueOf(minutes)
            .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateOvertimeAmount(
        BigDecimal dailyWageRate,
        BigDecimal overtimeHours
    ) {
        BigDecimal hourlyRate = dailyWageRate
            .divide(BigDecimal.valueOf(8), 2, RoundingMode.HALF_UP);

        BigDecimal firstTwoHours = overtimeHours.min(BigDecimal.valueOf(2));

        BigDecimal remainingHours = overtimeHours
            .subtract(firstTwoHours)
            .max(BigDecimal.ZERO);

        BigDecimal firstTwoAmount = firstTwoHours
            .multiply(hourlyRate)
            .multiply(BigDecimal.valueOf(1.5));

        BigDecimal remainingAmount = remainingHours
            .multiply(hourlyRate)
            .multiply(BigDecimal.valueOf(2));

        return firstTwoAmount
            .add(remainingAmount)
            .setScale(2, RoundingMode.HALF_UP);
    }

    private AttendanceLogResponse toAttendanceLogResponse(
        AttendanceLog attendanceLog
    ) {
        return new AttendanceLogResponse(
            attendanceLog.getId(),
            attendanceLog.getWorker().getId(),
            attendanceLog.getWorker().getName(),
            attendanceLog.getSite().getId(),
            attendanceLog.getSite().getSiteName(),
            attendanceLog.getClockInTime(),
            attendanceLog.getClockOutTime(),
            attendanceLog.getTotalHoursWorked(),
            attendanceLog.getOvertimeHours(),
            attendanceLog.isFlagged()
        );
    }

    private String activeWorkerKey(Long workerId) {
        return "active-worker:" + workerId;
    }
}

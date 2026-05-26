package hrms.controller;



import hrms.dto.*;
import hrms.service.AttendanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/attendance")
public class AttendanceController {

    private final AttendanceService attendanceService;

    @PostMapping("/clock-in")
    public AttendanceLogResponse clockIn(
        @RequestBody ClockInRequest request
    ) {
        return attendanceService.clockIn(request);
    }

    @PostMapping("/clock-out")
    public AttendanceLogResponse clockOut(
        @RequestBody ClockOutRequest request
    ) {
        return attendanceService.clockOut(request);
    }

    @GetMapping("/active")
    public List<ActiveWorkerResponse> activeWorkers() {
        return attendanceService.getActiveWorkers();
    }

    @GetMapping("/log")
    public PageResponse<AttendanceLogResponse> logs(
        @RequestParam Long workerId,

        @RequestParam
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate from,

        @RequestParam
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate to,

        @RequestParam(defaultValue = "0")
        int page,

        @RequestParam(defaultValue = "20")
        int size
    ) {

        Pageable pageable = PageRequest.of(page, size);

        return attendanceService.getLogs(
            workerId,
            from,
            to,
            pageable
        );
    }
}

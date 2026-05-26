package hrms.controller;


import hrms.dto.*;
import hrms.service.OvertimeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/overtime")
public class OvertimeController {

    private final OvertimeService overtimeService;

    @GetMapping("/summary/{workerId}")
    public OvertimeSummaryResponse summary(
        @PathVariable Long workerId,
        @RequestParam YearMonth month
    ) {

        return overtimeService.getSummary(
            workerId,
            month
        );
    }

    @PostMapping("/settle/{workerId}")
    public SettlementResponse settle(
        @PathVariable Long workerId,
        @RequestParam YearMonth month
    ) {

        return overtimeService.settle(
            workerId,
            month
        );
    }
}

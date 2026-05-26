package hrms.service;


import hrms.dto.*;
import hrms.entity.*;
import hrms.exception.ApiException;
import hrms.repository.OvertimeEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OvertimeService {

    private final OvertimeEntryRepository overtimeEntryRepository;

    public OvertimeSummaryResponse getSummary(Long workerId, YearMonth month) {
        LocalDate start = month.atDay(1);
        LocalDate end = month.atEndOfMonth();

        List<OvertimeEntry> entries =
            overtimeEntryRepository.findByWorkerIdAndDateBetween(workerId, start, end);

        BigDecimal totalHours = entries.stream()
            .map(OvertimeEntry::getOvertimeHours)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalAmount = entries.stream()
            .map(OvertimeEntry::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<OvertimeBreakdownResponse> breakdown = entries.stream()
            .map(entry -> new OvertimeBreakdownResponse(
                entry.getDate(),
                entry.getOvertimeHours(),
                entry.getAmount(),
                entry.getSettlementStatus().name()
            ))
            .toList();

        return new OvertimeSummaryResponse(
            workerId,
            month.toString(),
            totalHours,
            totalAmount,
            breakdown
        );
    }

    @Transactional
    public SettlementResponse settle(Long workerId, YearMonth month) {
        YearMonth currentMonth = YearMonth.now();

        if (!month.isBefore(currentMonth)) {
            throw new ApiException(
                "CURRENT_MONTH_SETTLEMENT_NOT_ALLOWED",
                "Cannot settle current or future month",
                HttpStatus.BAD_REQUEST
            );
        }

        LocalDate start = month.atDay(1);
        LocalDate end = month.atEndOfMonth();

        List<OvertimeEntry> pendingEntries =
            overtimeEntryRepository.findByWorkerIdAndDateBetweenAndSettlementStatus(
                workerId,
                start,
                end,
                SettlementStatus.PENDING
            );

        if (pendingEntries.isEmpty()) {
            throw new ApiException(
                "NO_PENDING_OVERTIME",
                "No pending overtime entries found",
                HttpStatus.NOT_FOUND
            );
        }

        BigDecimal totalAmount = pendingEntries.stream()
            .map(OvertimeEntry::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        pendingEntries.forEach(entry ->
            entry.setSettlementStatus(SettlementStatus.SETTLED)
        );

        overtimeEntryRepository.saveAll(pendingEntries);

        return new SettlementResponse(
            workerId,
            month.toString(),
            totalAmount,
            "SETTLED"
        );
    }
}

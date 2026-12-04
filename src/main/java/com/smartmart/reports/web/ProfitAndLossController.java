package com.smartmart.reports.web;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.smartmart.reports.service.ProfitAndLossService;

import lombok.RequiredArgsConstructor;

/** The profit and loss report, reports/profit-loss.html (SCRUM-74). Managers only (SecurityConfig). */
@Controller
@RequiredArgsConstructor
class ProfitAndLossController {

    private final ProfitAndLossService reports;

    @GetMapping("/reports/profit-loss")
    String show(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                Model model) {
        LocalDate today = reports.today();
        LocalDate last = to == null || to.isAfter(today) ? today : to;
        LocalDate first = from == null ? last.withDayOfMonth(1) : from;
        if (first.isAfter(last)) {
            model.addAttribute("dateError", "The start day must not be after the end day, so one day is shown");
            first = last;
        }
        model.addAttribute("report", reports.report(first, last));
        model.addAttribute("today", today);
        model.addAttribute("activeNav", "profit-loss");
        return "reports/profit-loss";
    }
}

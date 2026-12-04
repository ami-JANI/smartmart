package com.smartmart.pos.web;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.smartmart.auth.service.AccountDetails;
import com.smartmart.pos.service.RegisterRuleException;
import com.smartmart.pos.service.RegisterService;

import lombok.RequiredArgsConstructor;

/**
 * Cash register shifts (SCRUM-71): the cashier's own shift at /register
 * (pos/register.html) and the manager's list of closed shifts at
 * /reports/register (reports/register.html).
 */
@Controller
@RequiredArgsConstructor
class RegisterController {

    private static final String TO_REGISTER = "redirect:/register";
    private static final int MAX_PAGE_SIZE = 100;

    private final RegisterService register;

    @GetMapping("/register")
    String shift(@AuthenticationPrincipal AccountDetails cashier, Model model) {
        model.addAttribute("shift", register.current(cashier.getId()).orElse(null));
        model.addAttribute("activeNav", "register");
        return "pos/register";
    }

    @PostMapping("/register/open")
    String open(@RequestParam(required = false) String openingCash, @AuthenticationPrincipal AccountDetails cashier,
                RedirectAttributes redirect) {
        try {
            register.open(cashier.getId(), amount(openingCash));
            redirect.addFlashAttribute("message", "Shift opened");
        } catch (RegisterRuleException refused) {
            redirect.addFlashAttribute("error", refused.getMessage());
        }
        return TO_REGISTER;
    }

    @PostMapping("/register/close")
    String close(@RequestParam(required = false) String countedCash, @RequestParam(required = false) String note,
                 @AuthenticationPrincipal AccountDetails cashier, RedirectAttributes redirect) {
        try {
            String shortNote = note == null || note.length() <= 255 ? note : note.substring(0, 255);
            redirect.addFlashAttribute("closed", register.close(cashier.getId(), amount(countedCash), shortNote));
            redirect.addFlashAttribute("message", "Shift closed");
        } catch (RegisterRuleException refused) {
            redirect.addFlashAttribute("error", refused.getMessage());
        }
        return TO_REGISTER;
    }

    @GetMapping("/reports/register")
    String report(@PageableDefault(size = 50) Pageable requested, Model model) {
        Pageable pageable = PageRequest.of(requested.getPageNumber(), Math.min(requested.getPageSize(), MAX_PAGE_SIZE));
        model.addAttribute("page", register.closed(pageable));
        model.addAttribute("activeNav", "reports");
        return "reports/register";
    }

    /** Parses a taka amount; null when blank or not a number, which the service refuses. */
    private static BigDecimal amount(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(text.strip()).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }
}

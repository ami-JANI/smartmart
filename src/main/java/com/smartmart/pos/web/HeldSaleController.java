package com.smartmart.pos.web;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.smartmart.auth.service.AccountDetails;
import com.smartmart.pos.domain.CartRuleException;
import com.smartmart.pos.service.HeldSaleService;

import lombok.RequiredArgsConstructor;

/**
 * Hold the current sale and resume it later (SCRUM-72). The held list is
 * pos/held.html; holding and resuming go back to the POS screen.
 */
@Controller
@RequestMapping("/pos/held")
@RequiredArgsConstructor
class HeldSaleController {

    private static final String TO_POS = "redirect:/pos";
    private static final String TO_LIST = "redirect:/pos/held";

    private final HeldSaleService heldSales;

    @GetMapping
    String list(@AuthenticationPrincipal AccountDetails cashier, Model model) {
        model.addAttribute("heldSales", heldSales.list(cashier.getId()));
        model.addAttribute("activeNav", "pos");
        return "pos/held";
    }

    @PostMapping
    String hold(@RequestParam(required = false) String note, @AuthenticationPrincipal AccountDetails cashier,
                RedirectAttributes redirect) {
        try {
            heldSales.hold(cashier.getId(), note == null || note.length() <= 120 ? note : note.substring(0, 120));
            redirect.addFlashAttribute("message", "Sale held. Resume it from Held sales.");
        } catch (CartRuleException refused) {
            redirect.addFlashAttribute("error", refused.getMessage());
        }
        return TO_POS;
    }

    @PostMapping("/{id}/resume")
    String resume(@PathVariable Long id, @AuthenticationPrincipal AccountDetails cashier,
                  RedirectAttributes redirect) {
        try {
            List<String> leftOut = heldSales.resume(id, cashier.getId());
            redirect.addFlashAttribute("message", leftOut.isEmpty()
                    ? "Sale resumed at today's prices"
                    : "Sale resumed at today's prices. No longer for sale, so left out: " + String.join(", ", leftOut));
            return TO_POS;
        } catch (CartRuleException refused) {
            redirect.addFlashAttribute("error", refused.getMessage());
            return TO_LIST;
        }
    }

    @PostMapping("/{id}/discard")
    String discard(@PathVariable Long id, @AuthenticationPrincipal AccountDetails cashier,
                   RedirectAttributes redirect) {
        try {
            heldSales.discard(id, cashier.getId());
            redirect.addFlashAttribute("message", "Held sale discarded");
        } catch (CartRuleException refused) {
            redirect.addFlashAttribute("error", refused.getMessage());
        }
        return TO_LIST;
    }
}

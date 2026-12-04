package com.smartmart.reports.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.smartmart.auth.service.AccountDetails;
import com.smartmart.reports.domain.ExpenseCategory;
import com.smartmart.reports.service.ExpenseService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Shop expenses, reports/expenses.html: the list and the form to add one (SCRUM-74). */
@Controller
@RequestMapping("/expenses")
@RequiredArgsConstructor
class ExpenseController {

    private static final String FORM = "expenseForm";
    private static final int MAX_PAGE_SIZE = 100;

    private final ExpenseService expenses;

    @GetMapping
    String list(@PageableDefault(size = 20) Pageable requested, Model model) {
        ExpenseForm form = new ExpenseForm();
        form.setSpentOn(expenses.today());
        model.addAttribute(FORM, form);
        return page(requested, model);
    }

    @PostMapping
    String record(@Valid @ModelAttribute(FORM) ExpenseForm form, BindingResult errors,
                  @AuthenticationPrincipal AccountDetails user, Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors() && form.getSpentOn().isAfter(expenses.today())) {
            errors.rejectValue("spentOn", "expense.future", "The day cannot be in the future");
        }
        if (errors.hasErrors()) {
            return page(Pageable.ofSize(20), model);
        }
        expenses.record(form.getSpentOn(), form.getCategory(), form.getAmount(), form.getNote(), user.getId());
        redirect.addFlashAttribute("message", "Expense recorded");
        return "redirect:/expenses";
    }

    private String page(Pageable requested, Model model) {
        model.addAttribute("page", expenses.list(PageRequest.of(requested.getPageNumber(),
                Math.min(requested.getPageSize(), MAX_PAGE_SIZE))));
        model.addAttribute("categories", ExpenseCategory.values());
        model.addAttribute("today", expenses.today());
        model.addAttribute("activeNav", "expenses");
        return "reports/expenses";
    }
}

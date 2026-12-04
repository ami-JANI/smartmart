package com.smartmart.pos.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.smartmart.auth.service.AccountDetails;
import com.smartmart.pos.service.ReturnRuleException;
import com.smartmart.pos.service.ReturnService;
import com.smartmart.pos.service.SaleNotFoundException;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Customer returns (SCRUM-69): pos/returns.html lists them and
 * pos/return-form.html records one against an invoice.
 */
@Controller
@RequestMapping("/returns")
@RequiredArgsConstructor
class ReturnController {

    private static final String LIST_PAGE = "pos/returns";
    private static final String FORM_PAGE = "pos/return-form";
    private static final String FORM = "returnForm";
    private static final int MAX_PAGE_SIZE = 100;

    private final ReturnService returns;

    @GetMapping
    String list(@PageableDefault(size = 20) Pageable requested, Model model) {
        model.addAttribute("page", returns.list(PageRequest.of(requested.getPageNumber(),
                Math.min(requested.getPageSize(), MAX_PAGE_SIZE))));
        model.addAttribute("activeNav", "returns");
        return LIST_PAGE;
    }

    /** Without an invoice number, only the search box shows. */
    @GetMapping("/new")
    String newForm(@RequestParam(required = false) String invoice, Model model) {
        model.addAttribute("invoice", invoice);
        if (invoice != null && !invoice.isBlank()) {
            try {
                Long saleId = returns.saleIdForInvoice(invoice);
                ReturnForm form = new ReturnForm();
                form.setSaleId(saleId);
                model.addAttribute(FORM, form);
                model.addAttribute("sale", returns.returnable(saleId));
            } catch (SaleNotFoundException missing) {
                model.addAttribute("error", "No sale has invoice number " + invoice.strip());
            }
        }
        model.addAttribute("activeNav", "returns");
        return FORM_PAGE;
    }

    @PostMapping
    String record(@Valid @ModelAttribute(FORM) ReturnForm form, BindingResult errors,
                  @AuthenticationPrincipal AccountDetails cashier, Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                returns.record(form.getSaleId(), form.toData(), cashier.getId());
                redirect.addFlashAttribute("message", "Return recorded. Give the customer the refund in cash.");
                return "redirect:/returns";
            } catch (ReturnRuleException refused) {
                errors.reject("return.rule", refused.getMessage());
            } catch (SaleNotFoundException missing) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, missing.getMessage());
            }
        }
        ReturnService.ReturnableSale sale = returns.returnable(form.getSaleId());
        model.addAttribute("sale", sale);
        model.addAttribute("invoice", sale.invoiceNumber());
        model.addAttribute("activeNav", "returns");
        return FORM_PAGE;
    }
}

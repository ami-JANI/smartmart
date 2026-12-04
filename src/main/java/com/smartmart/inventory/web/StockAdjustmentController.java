package com.smartmart.inventory.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.smartmart.auth.service.AccountDetails;
import com.smartmart.inventory.domain.AdjustmentReason;
import com.smartmart.inventory.service.InsufficientStockException;
import com.smartmart.inventory.service.ProductRuleException;
import com.smartmart.inventory.service.ProductService;
import com.smartmart.inventory.service.StockAdjustmentService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Stock adjustments and counts (SCRUM-70): inventory/adjustments.html lists
 * them, inventory/adjustment-form.html records one for a product.
 */
@Controller
@RequiredArgsConstructor
class StockAdjustmentController {

    private static final String FORM_PAGE = "inventory/adjustment-form";
    private static final String FORM = "stockAdjustmentForm";
    private static final int MAX_PAGE_SIZE = 100;

    private final StockAdjustmentService adjustments;
    private final ProductService products;

    @GetMapping("/stock-adjustments")
    String list(@PageableDefault(size = 20) Pageable requested, Model model) {
        model.addAttribute("page", adjustments.list(PageRequest.of(requested.getPageNumber(),
                Math.min(requested.getPageSize(), MAX_PAGE_SIZE))));
        model.addAttribute("activeNav", "adjustments");
        return "inventory/adjustments";
    }

    @GetMapping("/products/{id}/adjust")
    String form(@PathVariable Long id, Model model) {
        model.addAttribute(FORM, new StockAdjustmentForm());
        return page(id, model);
    }

    @PostMapping("/products/{id}/adjust")
    String adjust(@PathVariable Long id, @Valid @ModelAttribute(FORM) StockAdjustmentForm form, BindingResult errors,
                  @AuthenticationPrincipal AccountDetails user, Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                if (form.getReason() == AdjustmentReason.COUNT_CORRECTION) {
                    adjustments.count(id, form.getQuantity(), form.getNote(), user.getId());
                } else {
                    adjustments.adjust(id, form.getReason(), form.getQuantity(), form.getNote(), user.getId());
                }
                redirect.addFlashAttribute("message", "Stock adjusted");
                return "redirect:/products/" + id;
            } catch (ProductRuleException refused) {
                errors.rejectValue(refused.getField(), "adjustment.rule", refused.getMessage());
            } catch (InsufficientStockException refused) {
                errors.rejectValue("quantity", "adjustment.stock", refused.getMessage());
            }
        }
        return page(id, model);
    }

    private String page(Long productId, Model model) {
        model.addAttribute("product", products.get(productId));
        model.addAttribute("reasons", AdjustmentReason.values());
        model.addAttribute("activeNav", "products");
        return FORM_PAGE;
    }
}

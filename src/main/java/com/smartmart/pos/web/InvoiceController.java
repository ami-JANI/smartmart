package com.smartmart.pos.web;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;

import com.smartmart.pos.service.InvoiceService;
import com.smartmart.pos.service.InvoiceView;
import com.smartmart.pos.service.Receipts;
import com.smartmart.pos.service.SaleNotFoundException;
import com.smartmart.settings.service.ShopDetails;
import com.smartmart.settings.service.ShopSettings;

import lombok.RequiredArgsConstructor;

/**
 * The invoice page, pos/invoice.html: an 80 mm thermal receipt shown straight
 * after a sale (SCRUM-32, SCRUM-47). The sections under the items come
 * from {@link Receipts} (Decorator pattern).
 */
@Controller
@RequestMapping("/pos/invoices")
@RequiredArgsConstructor
class InvoiceController {

    private final InvoiceService invoices;
    private final ShopSettings shop;
    private final Receipts receipts;

    @GetMapping("/{saleId}")
    String show(@PathVariable Long saleId, Model model) {
        InvoiceView invoice;
        try {
            invoice = invoices.invoice(saleId);
        } catch (SaleNotFoundException missing) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, missing.getMessage());
        }
        ShopDetails details = shop.current();
        // autoPrint is a flash attribute, there only on the redirect from checkout; any later visit is a reprint.
        boolean reprint = !Boolean.TRUE.equals(model.getAttribute("autoPrint"));
        model.addAttribute("invoice", invoice);
        model.addAttribute("receipt", details);
        model.addAttribute("receiptSections", receipts.receiptFor(invoice, details, reprint).sections());
        model.addAttribute("activeNav", "pos");
        return "pos/invoice";
    }
}

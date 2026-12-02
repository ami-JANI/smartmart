package com.smartmart.inventory.web;

import java.io.IOException;
import java.io.InputStream;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.smartmart.inventory.service.DuplicateRule;
import com.smartmart.inventory.service.ProductImportResult;
import com.smartmart.inventory.service.ProductImportService;
import com.smartmart.inventory.service.ProductRuleException;

import lombok.RequiredArgsConstructor;

/** Bulk product import from a CSV file, on templates/inventory/product-import.html. */
@Controller
@RequestMapping("/products/import")
@RequiredArgsConstructor
class ProductImportController {

    private static final String PAGE = "inventory/product-import";
    private static final String SAMPLE = "samples/product-import-sample.csv";

    private final ProductImportService importService;

    @GetMapping
    String page(Model model) {
        addPageData(model, DuplicateRule.SKIP);
        return PAGE;
    }

    @GetMapping("/sample.csv")
    ResponseEntity<Resource> sample() {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("smartmart-products.csv").build().toString())
                .body(new ClassPathResource(SAMPLE));
    }

    @PostMapping
    String upload(@RequestParam(required = false) MultipartFile file,
                  @RequestParam(defaultValue = "SKIP") DuplicateRule duplicates,
                  Model model, RedirectAttributes redirect) throws IOException {
        addPageData(model, duplicates);
        if (file == null || file.isEmpty()) {
            model.addAttribute("fileError", "Choose a CSV file");
            return PAGE;
        }
        ProductImportResult result;
        try (InputStream csv = file.getInputStream()) {
            result = importService.importCsv(csv, duplicates);
        } catch (ProductRuleException refusal) {
            model.addAttribute("fileError", refusal.getMessage());
            return PAGE;
        }
        if (result.hasErrors()) {
            model.addAttribute("errors", result.errors());
            model.addAttribute("fileName", file.getOriginalFilename());
            return PAGE;
        }
        redirect.addFlashAttribute("message", "Import finished: " + result.added() + " added, "
                + result.updated() + " updated, " + result.skipped() + " skipped");
        return "redirect:/products";
    }

    private static void addPageData(Model model, DuplicateRule duplicates) {
        model.addAttribute("duplicates", duplicates);
        model.addAttribute("columns", ProductImportService.COLUMNS);
        model.addAttribute("activeNav", "products");
    }
}

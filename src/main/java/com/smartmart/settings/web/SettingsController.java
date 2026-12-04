package com.smartmart.settings.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.smartmart.settings.service.ShopSettingsService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** The administrator's shop settings page, settings/form.html (SCRUM-68). */
@Controller
@RequestMapping("/settings")
@RequiredArgsConstructor
class SettingsController {

    private static final String PAGE = "settings/form";
    private static final String FORM = "settingsForm";

    private final ShopSettingsService settings;

    @GetMapping
    String show(Model model) {
        model.addAttribute(FORM, SettingsForm.of(settings.current()));
        model.addAttribute("activeNav", "settings");
        return PAGE;
    }

    @PostMapping
    String save(@Valid @ModelAttribute(FORM) SettingsForm form, BindingResult errors, Model model,
                RedirectAttributes redirect) {
        if (errors.hasErrors()) {
            model.addAttribute("activeNav", "settings");
            return PAGE;
        }
        settings.update(form.toDetails());
        redirect.addFlashAttribute("message", "Settings saved");
        return "redirect:/settings";
    }
}

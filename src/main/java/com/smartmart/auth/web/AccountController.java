package com.smartmart.auth.web;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.smartmart.auth.service.AccountService;
import com.smartmart.auth.service.UserRuleException;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Changing your own password, or keeping the starting password the
 * administrator gave you (FR-AUTH-11). Open to every logged-in user.
 */
@Controller
@RequiredArgsConstructor
class AccountController {

    private static final String PAGE = "account/password";
    private static final String FORM = "changePasswordForm";

    private final AccountService accounts;

    @GetMapping("/account/password")
    String form(Model model) {
        model.addAttribute(FORM, new ChangePasswordForm());
        model.addAttribute("activeNav", "profile");
        return PAGE;
    }

    @PostMapping("/account/password")
    String change(@Valid @ModelAttribute(FORM) ChangePasswordForm form, BindingResult errors,
                  Authentication auth, Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                accounts.changePassword(auth.getName(), form.getCurrentPassword(), form.getNewPassword());
                redirect.addFlashAttribute("message", "Your password has been changed");
                return "redirect:/profile";
            } catch (UserRuleException refusal) {
                errors.rejectValue(refusal.getField(), "user.rule", refusal.getMessage());
            }
        }
        model.addAttribute("activeNav", "profile");
        return PAGE;
    }

    @PostMapping("/account/password/keep")
    String keep(Authentication auth, RedirectAttributes redirect) {
        accounts.keepStartingPassword(auth.getName());
        redirect.addFlashAttribute("message", "You kept the password the administrator gave you");
        return "redirect:/profile";
    }
}

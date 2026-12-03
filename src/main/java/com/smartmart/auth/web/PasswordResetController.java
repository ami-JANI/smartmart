package com.smartmart.auth.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.smartmart.auth.service.PasswordResetService;
import com.smartmart.auth.service.ResetLinkInvalidException;
import com.smartmart.auth.service.UserRuleException;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Forgot password (FR-AUTH-9): {@code /forgot-password} asks for a username
 * or email and always answers the same way; {@code /reset-password} opens
 * from the emailed link and sets the new password. Open to everyone.
 */
@Controller
@RequiredArgsConstructor
class PasswordResetController {

    private static final String FORGOT_PAGE = "forgot-password";
    private static final String RESET_PAGE = "reset-password";
    private static final String RESET_FORM = "resetPasswordForm";

    private final PasswordResetService resets;

    @GetMapping("/forgot-password")
    String forgotForm(Model model) {
        model.addAttribute("forgotPasswordForm", new ForgotPasswordForm());
        return FORGOT_PAGE;
    }

    @PostMapping("/forgot-password")
    String forgot(@Valid @ModelAttribute("forgotPasswordForm") ForgotPasswordForm form, BindingResult errors) {
        if (errors.hasErrors()) {
            return FORGOT_PAGE;
        }
        resets.requestReset(form.getAccount());
        return "redirect:/forgot-password?sent";
    }

    @GetMapping("/reset-password")
    String resetForm(@RequestParam(required = false) String token, Model model) {
        ResetPasswordForm form = new ResetPasswordForm();
        form.setToken(token);
        model.addAttribute(RESET_FORM, form);
        model.addAttribute("linkUsable", resets.isUsable(token));
        return RESET_PAGE;
    }

    @PostMapping("/reset-password")
    String reset(@Valid @ModelAttribute(RESET_FORM) ResetPasswordForm form, BindingResult errors, Model model) {
        boolean usable = resets.isUsable(form.getToken());
        model.addAttribute("linkUsable", usable);
        if (!usable || errors.hasErrors()) {
            return RESET_PAGE;
        }
        try {
            resets.resetPassword(form.getToken(), form.getPassword());
            return "redirect:/login?reset";
        } catch (ResetLinkInvalidException expired) {
            model.addAttribute("linkUsable", false);
        } catch (UserRuleException refusal) {
            errors.rejectValue(refusal.getField(), "user.rule", refusal.getMessage());
        }
        return RESET_PAGE;
    }
}

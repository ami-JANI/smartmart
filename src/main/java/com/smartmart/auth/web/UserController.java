package com.smartmart.auth.web;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.smartmart.auth.domain.RoleName;
import com.smartmart.auth.service.UserRuleException;
import com.smartmart.auth.service.UserService;
import com.smartmart.auth.service.UserSummary;
import com.smartmart.common.audit.AuditEvent;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** The user list and form pages in templates/users (SCRUM-21). Administrators only. */
@Controller
@RequestMapping("/users")
@RequiredArgsConstructor
class UserController {

    private static final String LIST_PAGE = "users/list";
    private static final String FORM_PAGE = "users/form";
    private static final String BACK_TO_LIST = "redirect:/users";
    private static final String FORM = "userForm";

    /** Every role but ADMIN: only the built-in administrator holds that one (FR-AUTH-7). */
    private static final List<String> STAFF_ROLES = Arrays.stream(RoleName.values())
            .filter(role -> role != RoleName.ADMIN).map(RoleName::name).toList();

    private final UserService userService;
    private final ApplicationEventPublisher events;

    @GetMapping
    String list(Model model) {
        model.addAttribute("users", userService.list());
        model.addAttribute("activeNav", "users");
        return LIST_PAGE;
    }

    @GetMapping("/new")
    String newForm(Model model) {
        model.addAttribute(FORM, new UserForm());
        addFormData(model, null);
        return FORM_PAGE;
    }

    @PostMapping
    String create(@Valid @ModelAttribute(FORM) UserForm form, BindingResult errors,
                  Model model, RedirectAttributes redirect) throws IOException {
        if (!errors.hasErrors()) {
            try {
                Long id = userService.create(form.toData());
                events.publishEvent(AuditEvent.of("USER_CREATED", "Created user #" + id + " " + form.getEmail()));
                redirect.addFlashAttribute("message", "User created");
                return BACK_TO_LIST;
            } catch (UserRuleException refusal) {
                errors.rejectValue(refusal.getField(), "user.rule", refusal.getMessage());
            }
        }
        addFormData(model, null);
        return FORM_PAGE;
    }

    @GetMapping("/{id}/edit")
    String editForm(@PathVariable Long id, Model model) {
        UserSummary user = userService.get(id);
        model.addAttribute(FORM, UserForm.of(user));
        addFormData(model, user);
        return FORM_PAGE;
    }

    @PostMapping("/{id}")
    String update(@PathVariable Long id, @Valid @ModelAttribute(FORM) UserForm form, BindingResult errors,
                  Model model, RedirectAttributes redirect) throws IOException {
        if (!errors.hasErrors()) {
            try {
                userService.update(id, form.toData());
                events.publishEvent(AuditEvent.of("USER_UPDATED", "Changed user #" + id + " " + form.getEmail()));
                redirect.addFlashAttribute("message", "User saved");
                return BACK_TO_LIST;
            } catch (UserRuleException refusal) {
                errors.rejectValue(refusal.getField(), "user.rule", refusal.getMessage());
            }
        }
        addFormData(model, userService.get(id));
        return FORM_PAGE;
    }

    @PostMapping("/{id}/deactivate")
    String deactivate(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            userService.deactivate(id);
            events.publishEvent(AuditEvent.of("USER_DEACTIVATED", "Deactivated user #" + id));
            redirect.addFlashAttribute("message", "User deactivated");
        } catch (UserRuleException refusal) {
            redirect.addFlashAttribute("error", refusal.getMessage());
        }
        return BACK_TO_LIST;
    }

    /** {@code user} is the account being edited, or null on the new-user form. */
    private void addFormData(Model model, UserSummary user) {
        model.addAttribute("editing", user != null);
        model.addAttribute("userId", user == null ? null : user.id());
        model.addAttribute("editingAdmin", user != null && user.administrator());
        model.addAttribute("adminUsername", user == null ? null : user.username());
        model.addAttribute("hasPhoto", user != null && user.hasPhoto());
        model.addAttribute("allRoles", STAFF_ROLES);
        model.addAttribute("activeNav", "users");
    }
}

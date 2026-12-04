package com.smartmart.auth.web;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.smartmart.auth.service.AccountDetails;

/**
 * Adds the logged-in user's name and roles to every page model, for the
 * menu in {@code layout/base.html}. Both are null when nobody is logged in.
 * {@code passwordChangeDue} shows the "change or keep your password" notice.
 * The Grafana address is added too, for the administrators' Monitoring link
 * (SCRUM-62); it is blank where Grafana is not running, and the link is hidden.
 */
@ControllerAdvice
class CurrentUserModel {

    private static final String ROLE_PREFIX = "ROLE_";

    @ModelAttribute("username")
    String username(Authentication authentication) {
        return authentication == null ? null : authentication.getName();
    }

    @Value("${smartmart.monitoring.grafana-url:}")
    private String grafanaUrl;

    @ModelAttribute("grafanaUrl")
    String grafanaUrl() {
        return grafanaUrl;
    }

    /** True while the user still has the starting password (FR-AUTH-11); the layout then asks them to change or keep it. */
    @ModelAttribute("passwordChangeDue")
    boolean passwordChangeDue(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof AccountDetails account
                && account.isPasswordChangeDue();
    }

    @ModelAttribute("roles")
    List<String> roles(Authentication authentication) {
        return authentication == null ? null : roleNames(authentication);
    }

    /** Role names without the {@code ROLE_} prefix, such as {@code CASHIER}. */
    static List<String> roleNames(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith(ROLE_PREFIX))
                .map(authority -> authority.substring(ROLE_PREFIX.length()))
                .toList();
    }
}

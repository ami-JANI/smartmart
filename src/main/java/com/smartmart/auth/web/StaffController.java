package com.smartmart.auth.web;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.smartmart.auth.service.StaffDirectory;

import lombok.RequiredArgsConstructor;

/**
 * Staff profiles (FR-AUTH-10): the staff list for the administrator and
 * managers, and one profile page. Who may see which profile is decided by
 * {@link StaffDirectory}; a profile the viewer may not see gets 403.
 * Only the administrator edits profiles, on the user form.
 */
@Controller
@RequiredArgsConstructor
class StaffController {

    private static final String PROFILE_PAGE = "staff/profile";

    private final StaffDirectory directory;

    @GetMapping("/staff")
    String list(Authentication auth, Model model) {
        model.addAttribute("staff", directory.visibleTo(auth.getName()));
        model.addAttribute("activeNav", "staff");
        return "staff/list";
    }

    @GetMapping("/profile")
    String own(Authentication auth, Model model) {
        model.addAttribute("profile", directory.own(auth.getName()));
        model.addAttribute("ownProfile", true);
        model.addAttribute("activeNav", "profile");
        return PROFILE_PAGE;
    }

    @GetMapping("/staff/{id}")
    String profile(@PathVariable Long id, Authentication auth, Model model) {
        model.addAttribute("profile", directory.profile(auth.getName(), id));
        model.addAttribute("ownProfile", false);
        model.addAttribute("activeNav", "staff");
        return PROFILE_PAGE;
    }

    /** Private to the browser that asked, and checked again each time, since it is personal data. */
    @GetMapping("/staff/{id}/photo")
    ResponseEntity<byte[]> photo(@PathVariable Long id, Authentication auth) {
        return directory.photo(auth.getName(), id)
                .map(photo -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(photo.contentType()))
                        .cacheControl(CacheControl.noCache().cachePrivate())
                        .body(photo.data()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}

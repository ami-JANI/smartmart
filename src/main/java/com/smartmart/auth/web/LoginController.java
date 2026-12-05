package com.smartmart.auth.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Shows the login page. There is no home page: "/" sends every signed-in user to the
 * dashboard (FR-AUTH-1), and the side menu links to every part the user's roles may open.
 */
@Controller
class LoginController {

    @GetMapping("/login")
    String login() {
        return "login";
    }

    @GetMapping("/")
    String start() {
        return "redirect:/dashboard";
    }
}

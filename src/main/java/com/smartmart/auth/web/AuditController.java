package com.smartmart.auth.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.smartmart.auth.service.AuditLog;

import lombok.RequiredArgsConstructor;

/** The administrator's audit log page, audit/list.html (SCRUM-75). Read only. */
@Controller
@RequestMapping("/audit")
@RequiredArgsConstructor
class AuditController {

    private static final int MAX_PAGE_SIZE = 100;

    private final AuditLog auditLog;

    @GetMapping
    String list(@RequestParam(required = false) String action, @PageableDefault(size = 50) Pageable requested,
                Model model) {
        Pageable pageable = PageRequest.of(requested.getPageNumber(), Math.min(requested.getPageSize(), MAX_PAGE_SIZE));
        model.addAttribute("page", auditLog.search(action, pageable));
        model.addAttribute("actions", auditLog.actions());
        model.addAttribute("action", action);
        model.addAttribute("activeNav", "audit");
        return "audit/list";
    }
}

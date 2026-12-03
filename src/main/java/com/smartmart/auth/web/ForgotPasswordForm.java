package com.smartmart.auth.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** The forgot-password form: a username or an email address (FR-AUTH-9). */
@Getter
@Setter
@NoArgsConstructor
public class ForgotPasswordForm {

    @NotBlank(message = "Enter your username or email")
    @Size(max = 120, message = "Enter at most 120 characters")
    private String account;
}

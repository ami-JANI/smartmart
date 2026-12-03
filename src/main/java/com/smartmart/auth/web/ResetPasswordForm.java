package com.smartmart.auth.web;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** The new-password form opened from a reset link (FR-AUTH-9). The service checks the password rules. */
@Getter
@Setter
@NoArgsConstructor
public class ResetPasswordForm {

    @NotBlank
    @Size(max = 100)
    private String token;

    @NotBlank(message = "Enter a new password")
    private String password = "";

    private String confirmPassword = "";

    @AssertTrue(message = "The two passwords do not match")
    public boolean isConfirmPasswordMatching() {
        return password == null || password.isEmpty() || password.equals(confirmPassword);
    }
}

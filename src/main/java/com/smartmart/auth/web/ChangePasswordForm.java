package com.smartmart.auth.web;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A logged-in user changing their own password (FR-AUTH-11). The service checks the password rules. */
@Getter
@Setter
@NoArgsConstructor
public class ChangePasswordForm {

    @NotBlank(message = "Enter your current password")
    private String currentPassword = "";

    @NotBlank(message = "Enter a new password")
    private String newPassword = "";

    private String confirmPassword = "";

    @AssertTrue(message = "The two passwords do not match")
    public boolean isConfirmPasswordMatching() {
        return newPassword == null || newPassword.isEmpty() || newPassword.equals(confirmPassword);
    }
}

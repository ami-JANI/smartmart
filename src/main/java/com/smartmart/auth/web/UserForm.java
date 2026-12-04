package com.smartmart.auth.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.smartmart.auth.domain.RoleName;
import com.smartmart.auth.service.UserData;
import com.smartmart.auth.service.UserSummary;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** The user form, with the field rules from the SRS (FR-AUTH-6, FR-AUTH-7). */
@Getter
@Setter
@NoArgsConstructor
public class UserForm {

    @NotBlank(message = "Full name is required")
    @Size(max = 100, message = "Full name can have at most 100 characters")
    private String fullName;

    // The login for staff (FR-AUTH-1); the service requires it for everyone but the administrator.
    @Email(message = "Enter a valid email address")
    @Size(max = 120, message = "Email can have at most 120 characters")
    private String email;

    // Empty is allowed here: on an edit it keeps the old password; the service requires one on create.
    @Pattern(regexp = "|.{8,}", message = "Password must be at least 8 characters")
    private String password = "";

    // Not sent for the administrator's account, whose role cannot change; the service checks staff have one.
    private List<RoleName> roles = new ArrayList<>();

    static UserForm of(UserSummary user) {
        UserForm form = new UserForm();
        form.fullName = user.fullName();
        form.email = user.email();
        form.roles = user.roles().stream().map(RoleName::valueOf).collect(Collectors.toCollection(ArrayList::new));
        return form;
    }

    UserData toData() {
        return new UserData(fullName, email, password, Set.copyOf(roles));
    }
}

package com.smartmart.auth.web;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

import com.smartmart.auth.domain.RoleName;
import com.smartmart.auth.service.PhotoUpload;
import com.smartmart.auth.service.StaffDetails;
import com.smartmart.auth.service.UserData;
import com.smartmart.auth.service.UserSummary;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** The user form, with the field rules from the SRS (FR-AUTH-6, FR-AUTH-7, FR-AUTH-10). */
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

    // The staff profile (FR-AUTH-10). Every field is optional; the service checks the NID is
    // free and the dates make sense. Not shown for the administrator's account.
    @Pattern(regexp = "|\\d{10}|\\d{13}|\\d{17}", message = "NID must have 10, 13 or 17 digits")
    private String nid;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @Past(message = "Date of birth must be in the past")
    private LocalDate dateOfBirth;

    @Pattern(regexp = "|\\+?[0-9][0-9 -]{6,18}", message = "Enter a phone number: digits, spaces, dashes and an optional + at the start")
    private String phone;

    @Size(max = 255, message = "Address can have at most 255 characters")
    private String address;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate joinedOn;

    // Empty keeps the current photo.
    private MultipartFile photo;

    private boolean removePhoto;

    static UserForm of(UserSummary user) {
        UserForm form = new UserForm();
        form.fullName = user.fullName();
        form.email = user.email();
        form.roles = user.roles().stream().map(RoleName::valueOf).collect(Collectors.toCollection(ArrayList::new));
        form.nid = user.staff().nid();
        form.dateOfBirth = user.staff().dateOfBirth();
        form.phone = user.staff().phone();
        form.address = user.staff().address();
        form.joinedOn = user.staff().joinedOn();
        return form;
    }

    UserData toData() throws IOException {
        PhotoUpload upload = photo == null || photo.isEmpty() ? null : new PhotoUpload(photo.getBytes());
        StaffDetails staff = new StaffDetails(nid, dateOfBirth, phone, address, joinedOn);
        return new UserData(fullName, email, password, Set.copyOf(roles), staff, upload, removePhoto);
    }
}

package com.smartmart.auth.service;

import java.time.LocalDate;

/**
 * A staff member's HR details (FR-AUTH-10). Any field may be null when it is
 * not recorded yet. {@code nid} is the Bangladesh National ID number.
 */
public record StaffDetails(String nid, LocalDate dateOfBirth, String phone, String address, LocalDate joinedOn) {

    /** Nothing recorded. */
    public static final StaffDetails NONE = new StaffDetails(null, null, null, null, null);
}

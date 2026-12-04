package com.smartmart.auth.service;

import java.util.List;
import java.util.Optional;

/**
 * Who may see which staff profile (FR-AUTH-10). The administrator sees every
 * account. A manager sees their own profile and those of the staff under them:
 * every cashier and inventory staff member (the shop has one branch, so all of
 * them). A cashier or inventory staff member sees only their own profile.
 * Viewers are named by their login, so the rule follows their roles as stored now.
 */
public interface StaffDirectory {

    /**
     * The staff the viewer may see, other than the viewer, by name. Never the administrator.
     *
     * @throws UserNotFoundException if the viewer does not exist
     */
    List<UserSummary> visibleTo(String viewerLogin);

    /** The viewer's own account and profile. */
    UserSummary own(String viewerLogin);

    /**
     * @throws UserNotFoundException if the user does not exist
     * @throws org.springframework.security.access.AccessDeniedException if the viewer may not see them
     */
    UserSummary profile(String viewerLogin, Long userId);

    /**
     * The photo, if the viewer may see the profile and a photo is stored.
     *
     * @throws org.springframework.security.access.AccessDeniedException if the viewer may not see the profile
     */
    Optional<Photo> photo(String viewerLogin, Long userId);

    /** A stored photo: the image bytes and their content type, such as image/png. */
    record Photo(String contentType, byte[] data) {
    }
}

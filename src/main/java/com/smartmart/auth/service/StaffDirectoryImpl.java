package com.smartmart.auth.service;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartmart.auth.domain.RoleName;
import com.smartmart.auth.domain.User;
import com.smartmart.auth.repository.StaffPhotoRepository;
import com.smartmart.auth.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Reads from the primary, like the rest of user administration, so a profile
 * shows a change the administrator has just saved.
 */
@Service
@RequiredArgsConstructor
class StaffDirectoryImpl implements StaffDirectory {

    private final UserRepository users;
    private final StaffPhotoRepository photos;
    private final UserService userService;

    @Override
    @Transactional
    public List<UserSummary> visibleTo(String viewerLogin) {
        User viewer = viewer(viewerLogin);
        return users.findAll().stream()
                .filter(user -> !user.getId().equals(viewer.getId()) && !user.isAdministrator())
                .filter(user -> maySee(viewer, user))
                .sorted(Comparator.comparing(User::getFullName, String.CASE_INSENSITIVE_ORDER))
                .map(user -> userService.get(user.getId()))
                .toList();
    }

    @Override
    @Transactional
    public UserSummary own(String viewerLogin) {
        return userService.get(viewer(viewerLogin).getId());
    }

    @Override
    @Transactional
    public UserSummary profile(String viewerLogin, Long userId) {
        requireMaySee(viewer(viewerLogin), userId);
        return userService.get(userId);
    }

    @Override
    @Transactional
    public Optional<Photo> photo(String viewerLogin, Long userId) {
        requireMaySee(viewer(viewerLogin), userId);
        return photos.findById(userId).map(photo -> new Photo(photo.getContentType(), photo.getData()));
    }

    private User viewer(String login) {
        return users.findByUsername(login).orElseThrow(() -> new UserNotFoundException(null));
    }

    private void requireMaySee(User viewer, Long userId) {
        User target = users.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
        if (!maySee(viewer, target)) {
            throw new AccessDeniedException("Not allowed to see this profile");
        }
    }

    /** The visibility rule in {@link StaffDirectory}, on the roles as stored now. */
    static boolean maySee(User viewer, User target) {
        if (viewer.isAdministrator() || viewer.getId().equals(target.getId())) {
            return true;
        }
        return viewer.roleNames().contains(RoleName.MANAGER)
                && !target.roleNames().contains(RoleName.ADMIN)
                && !target.roleNames().contains(RoleName.MANAGER);
    }
}

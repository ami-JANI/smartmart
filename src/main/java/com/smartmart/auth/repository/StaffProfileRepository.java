package com.smartmart.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.smartmart.auth.domain.StaffProfile;

public interface StaffProfileRepository extends JpaRepository<StaffProfile, Long> {

    boolean existsByNidAndUserIdNot(String nid, Long userId);
}

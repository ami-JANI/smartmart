package com.smartmart.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.smartmart.auth.domain.StaffPhoto;

public interface StaffPhotoRepository extends JpaRepository<StaffPhoto, Long> {
}

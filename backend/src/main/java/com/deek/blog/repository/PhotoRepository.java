package com.deek.blog.repository;

import com.deek.blog.entity.Photo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PhotoRepository extends JpaRepository<Photo, Long> {
    List<Photo> findAllByOrderBySortAscCreatedAtDesc();
    List<Photo> findByGroupNameOrderBySortAscCreatedAtDesc(String groupName);
}

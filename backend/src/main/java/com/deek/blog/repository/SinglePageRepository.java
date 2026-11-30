package com.deek.blog.repository;

import com.deek.blog.entity.SinglePage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SinglePageRepository extends JpaRepository<SinglePage, Long> {
    Optional<SinglePage> findFirstBySlugAndStatus(String slug, String status);
    List<SinglePage> findByStatusOrderByCreatedAtDesc(String status);
    List<SinglePage> findAllByOrderByCreatedAtDesc();
    boolean existsBySlug(String slug);
    boolean existsBySlugAndIdNot(String slug, Long id);
}

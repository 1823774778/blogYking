package com.deek.blog.repository;

import com.deek.blog.entity.Moment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MomentRepository extends JpaRepository<Moment, Long> {
    Page<Moment> findByVisibleTrueOrderByPinnedDescCreatedAtDesc(Pageable pageable);
    Page<Moment> findAllByOrderByPinnedDescCreatedAtDesc(Pageable pageable);
}

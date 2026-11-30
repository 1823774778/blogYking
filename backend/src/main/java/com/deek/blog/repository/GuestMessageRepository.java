package com.deek.blog.repository;

import com.deek.blog.entity.GuestMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GuestMessageRepository extends JpaRepository<GuestMessage, Long> {
    Page<GuestMessage> findByStatusOrderByPinnedDescCreatedAtDesc(String status, Pageable pageable);
    Page<GuestMessage> findAllByOrderByPinnedDescCreatedAtDesc(Pageable pageable);
    List<GuestMessage> findByParentIdOrderByCreatedAtAsc(Long parentId);
}

package com.deek.blog.repository;

import com.deek.blog.entity.FriendLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FriendLinkRepository extends JpaRepository<FriendLink, Long> {
    List<FriendLink> findByStatusOrderBySortAscCreatedAtDesc(String status);
    List<FriendLink> findAllByOrderBySortAscCreatedAtDesc();
}

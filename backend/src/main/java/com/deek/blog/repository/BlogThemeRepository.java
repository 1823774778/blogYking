package com.deek.blog.repository;

import com.deek.blog.entity.BlogTheme;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BlogThemeRepository extends JpaRepository<BlogTheme, String> {

    List<BlogTheme> findAllByOrderByActiveDescInstalledAtDesc();

    Optional<BlogTheme> findFirstByActiveTrue();
}

package com.comicbook.repository;

import com.comicbook.model.SavedComic;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SavedComicRepository extends JpaRepository<SavedComic, String> {
    List<SavedComic> findByUserIdOrderByCreatedAtDesc(String userId);
    boolean existsByUserIdAndComicId(String userId, String comicId);
    void deleteByUserIdAndComicId(String userId, String comicId);
}

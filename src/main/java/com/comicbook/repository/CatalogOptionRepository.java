package com.comicbook.repository;

import com.comicbook.model.CatalogOption;
import com.comicbook.model.enums.CatalogCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CatalogOptionRepository extends JpaRepository<CatalogOption, String> {
    List<CatalogOption> findByCategoryAndDeletedFalseOrderByNameAsc(CatalogCategory category);
    List<CatalogOption> findByCategoryOrderByNameAsc(CatalogCategory category);
}

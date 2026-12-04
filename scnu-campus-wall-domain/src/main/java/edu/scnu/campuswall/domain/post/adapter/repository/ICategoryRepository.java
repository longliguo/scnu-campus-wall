package edu.scnu.campuswall.domain.post.adapter.repository;

import edu.scnu.campuswall.domain.post.model.entity.CategoryEntity;
import java.util.List;

public interface ICategoryRepository {
    List<CategoryEntity> listCategories();
    boolean insertCategory(CategoryEntity category);
    boolean updateCategory(String id, String label, int sortOrder, boolean publishable);
}

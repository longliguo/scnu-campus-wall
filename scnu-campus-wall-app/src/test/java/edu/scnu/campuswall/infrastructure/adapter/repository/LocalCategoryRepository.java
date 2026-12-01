package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.ICategoryRepository;
import edu.scnu.campuswall.domain.post.model.entity.CategoryEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class LocalCategoryRepository implements ICategoryRepository {
    private final List<CategoryEntity> categories = new ArrayList<>();
    public LocalCategoryRepository() {
        for (CategoryEnumVO category : CategoryEnumVO.values()) {
            categories.add(new CategoryEntity(category.code(), category.code(), category.label(), (category.ordinal() + 1) * 10, true));
        }
    }

    @Override
    public synchronized List<CategoryEntity> listCategories() {
        return categories.stream().sorted(Comparator.comparingInt(CategoryEntity::sortOrder).thenComparing(CategoryEntity::code)).toList();
    }

    @Override
    public synchronized boolean insertCategory(CategoryEntity category) {
        if (categories.stream().anyMatch((CategoryEntity item) -> item.code().equals(category.code()))) return false;
        categories.add(category);
        return true;
    }

    @Override
    public synchronized boolean updateCategory(String id, String label, int sortOrder, boolean enabled) {
        for (int index = 0; index < categories.size(); index++) {
            CategoryEntity item = categories.get(index);
            if (item.id().equals(id)) {
                categories.set(index, new CategoryEntity(id, item.code(), label, sortOrder, enabled));
                return true;
            }
        }
        return false;
    }
}

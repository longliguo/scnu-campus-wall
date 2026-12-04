package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.ICategoryRepository;
import edu.scnu.campuswall.domain.post.model.entity.CategoryEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryVO;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class LocalCategoryRepository implements ICategoryRepository {
    private final List<CategoryEntity> categories = new ArrayList<>();
    public LocalCategoryRepository() {
        int order = 0;
        for (CategoryVO category : List.of(new CategoryVO("used", "二手闲置", true), new CategoryVO("help", "打听求助", true), new CategoryVO("life", "分享生活", true), new CategoryVO("talk", "吐槽爆料", true), new CategoryVO("social", "恋爱社交", true), new CategoryVO("group", "拼车拼单", true), new CategoryVO("feature", "校花校草", false))) {
            categories.add(new CategoryEntity(category.code(), category.code(), category.label(), ++order * 10, category.publishable()));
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
    public synchronized boolean updateCategory(String id, String label, int sortOrder, boolean publishable) {
        for (int index = 0; index < categories.size(); index++) {
            CategoryEntity item = categories.get(index);
            if (item.id().equals(id)) {
                categories.set(index, new CategoryEntity(id, item.code(), label, sortOrder, publishable));
                return true;
            }
        }
        return false;
    }
}

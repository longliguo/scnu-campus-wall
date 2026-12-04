package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.ICategoryRepository;
import edu.scnu.campuswall.domain.post.model.entity.CategoryEntity;
import edu.scnu.campuswall.infrastructure.dao.ICategoryDao;
import edu.scnu.campuswall.infrastructure.dao.po.PostCategoryPO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public class MysqlCategoryRepository implements ICategoryRepository {
    private final ICategoryDao categories;
    public MysqlCategoryRepository(ICategoryDao categories) { this.categories = categories; }

    @Override
    public List<CategoryEntity> listCategories() {
        return categories.listCategories().stream().map((PostCategoryPO row) ->
                new CategoryEntity(row.getId(), row.getCode(), row.getLabel(), row.getSortOrder(), row.getPublishable())).toList();
    }

    @Override
    public boolean insertCategory(CategoryEntity category) {
        PostCategoryPO row = new PostCategoryPO();
        row.setId(category.id());
        row.setCode(category.code());
        row.setLabel(category.label());
        row.setSortOrder(category.sortOrder());
        row.setPublishable(category.publishable());
        try {
            return categories.insertCategory(row) == 1;
        } catch (DuplicateKeyException error) {
            return false;
        }
    }

    @Override
    public boolean updateCategory(String id, String label, int sortOrder, boolean publishable) {
        return categories.updateCategory(id, label, sortOrder, publishable) == 1;
    }
}

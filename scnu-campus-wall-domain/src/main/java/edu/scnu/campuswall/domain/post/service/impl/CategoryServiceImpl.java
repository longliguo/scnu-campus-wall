package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.domain.post.adapter.repository.ICategoryRepository;
import edu.scnu.campuswall.domain.post.model.entity.CategoryEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryVO;
import edu.scnu.campuswall.domain.post.service.ICategoryService;
import edu.scnu.campuswall.types.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class CategoryServiceImpl implements ICategoryService {
    private final ICategoryRepository categories;

    public CategoryServiceImpl(ICategoryRepository categories) { this.categories = categories; }

    @Override
    public List<CategoryEntity> list() { return categories.listCategories(); }

    @Override
    public CategoryVO require(String code) {
        return list().stream().filter((CategoryEntity item) -> item.code().equals(code))
                .map((CategoryEntity item) -> new CategoryVO(item.code(), item.label(), item.publishable()))
                .findFirst().orElseThrow(() -> BusinessException.invalid("请选择有效的帖子分类"));
    }
}

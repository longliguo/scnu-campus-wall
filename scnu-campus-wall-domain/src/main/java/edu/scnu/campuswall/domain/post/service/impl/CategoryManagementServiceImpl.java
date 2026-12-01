package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.domain.admin.service.IAdminAccountService;
import edu.scnu.campuswall.domain.post.adapter.repository.ICategoryRepository;
import edu.scnu.campuswall.domain.post.model.entity.CategoryEntity;
import edu.scnu.campuswall.domain.post.service.ICategoryManagementService;
import edu.scnu.campuswall.types.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.UUID;

@Service
public class CategoryManagementServiceImpl implements ICategoryManagementService {
    private final IAdminAccountService admins;
    private final ICategoryRepository categories;

    public CategoryManagementServiceImpl(IAdminAccountService admins, ICategoryRepository categories) {
        this.admins = admins;
        this.categories = categories;
    }

    @Override
    public List<CategoryEntity> list(String admin) {
        admins.requireAdmin(admin);
        return categories.listCategories();
    }

    @Override
    public void create(String admin, String code, String label, Integer sortOrder, Boolean enabled) {
        admins.requireAdmin(admin);
        if (code == null || !code.matches("[a-z][a-z0-9_]{0,23}")) {
            throw BusinessException.invalid("分类代码须为 1 至 24 位小写字母、数字或下划线，以字母开头");
        }
        String text = validate(label, sortOrder, enabled);
        if (!categories.insertCategory(new CategoryEntity(UUID.randomUUID().toString(), code, text, sortOrder, enabled))) {
            throw BusinessException.invalid("分类代码已存在");
        }
    }

    @Override
    public void update(String admin, String id, String label, Integer sortOrder, Boolean enabled) {
        admins.requireAdmin(admin);
        String text = validate(label, sortOrder, enabled);
        if (!categories.updateCategory(id, text, sortOrder, enabled)) throw BusinessException.missing("分类不存在");
    }

    private String validate(String label, Integer sortOrder, Boolean enabled) {
        String text = label == null ? "" : label.strip();
        if (text.isEmpty() || text.length() > 24) throw BusinessException.invalid("分类名称应为 1 至 24 字");
        if (sortOrder == null || sortOrder < 0 || sortOrder > 65535) throw BusinessException.invalid("排序应为 0 至 65535 的整数");
        if (enabled == null) throw BusinessException.invalid("请选择启停状态");
        return text;
    }
}

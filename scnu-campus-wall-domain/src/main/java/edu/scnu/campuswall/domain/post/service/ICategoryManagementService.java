package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.domain.post.model.entity.CategoryEntity;
import java.util.List;

public interface ICategoryManagementService {
    List<CategoryEntity> list(String admin);
    void create(String admin, String code, String label, Integer sortOrder, Boolean publishable);
    void update(String admin, String id, String label, Integer sortOrder, Boolean publishable);
}

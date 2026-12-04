package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.domain.post.model.entity.CategoryEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryVO;
import java.util.List;

public interface ICategoryService {
    List<CategoryEntity> list();
    CategoryVO require(String code);
}

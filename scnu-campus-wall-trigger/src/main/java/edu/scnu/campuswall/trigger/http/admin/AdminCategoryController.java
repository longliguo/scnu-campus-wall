package edu.scnu.campuswall.trigger.http.admin;

import edu.scnu.campuswall.api.dto.admin.AdminCategoryDTO.*;
import edu.scnu.campuswall.domain.post.model.entity.CategoryEntity;
import edu.scnu.campuswall.domain.post.service.ICategoryManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/admin/v1/categories")
public class AdminCategoryController {
    private final ICategoryManagementService categories;
    public AdminCategoryController(ICategoryManagementService categories) { this.categories = categories; }

    @GetMapping
    public List<CategoryResponseDTO> list(@AuthenticationPrincipal AdminPrincipal admin) {
        return categories.list(admin.id()).stream().map((CategoryEntity item) ->
                new CategoryResponseDTO(item.id(), item.code(), item.label(), item.sortOrder(), item.publishable())).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void create(@AuthenticationPrincipal AdminPrincipal admin, @RequestBody CreateRequestDTO request) {
        categories.create(admin.id(), request.code(), request.label(), request.sortOrder(), request.publishable());
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@AuthenticationPrincipal AdminPrincipal admin, @PathVariable String id, @RequestBody UpdateRequestDTO request) {
        categories.update(admin.id(), id, request.label(), request.sortOrder(), request.publishable());
    }
}

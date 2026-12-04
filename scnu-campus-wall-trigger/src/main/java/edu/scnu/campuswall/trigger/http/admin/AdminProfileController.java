package edu.scnu.campuswall.trigger.http.admin;

import edu.scnu.campuswall.api.dto.admin.AdminModerationDTO.UserResponseDTO;
import edu.scnu.campuswall.api.dto.admin.AdminModerationDTO.BanRequestDTO;
import edu.scnu.campuswall.api.dto.PageResponseDTO;
import edu.scnu.campuswall.domain.profile.service.IProfileModerationService;
import edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.trigger.http.mapper.PageCursorHttpMapper;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/admin/v1/users")
public class AdminProfileController {
    private final IProfileModerationService users;
    public AdminProfileController(IProfileModerationService users) { this.users = users; }
    @GetMapping
    public PageResponseDTO<UserResponseDTO> list(@AuthenticationPrincipal AdminPrincipal admin,
            @RequestParam(defaultValue = "") String keyword, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String cursor) {
        PageVO<UserModerationEntity> page = users.listUsers(admin.id(), keyword, size, PageCursorHttpMapper.parse(cursor));
        return new PageResponseDTO<>(page.items().stream().map((UserModerationEntity item) -> new UserResponseDTO(
                item.id(), item.userCode(), item.nickname(), item.banned(), item.createdAt())).toList(),
                page.hasMore(), PageCursorHttpMapper.encode(page.nextCursor()));
    }
    @PutMapping("/{code}/ban")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ban(@AuthenticationPrincipal AdminPrincipal admin, @PathVariable String code, @RequestBody BanRequestDTO request) {
        if (request.banned() == null) throw BusinessException.invalid("请指定封禁状态");
        users.setBanned(admin.id(), code, request.banned());
    }
    @GetMapping("/pages")
    public edu.scnu.campuswall.api.dto.admin.NumberedPageResponseDTO<UserResponseDTO> listPage(@AuthenticationPrincipal AdminPrincipal admin,
            @RequestParam(defaultValue = "") String keyword, @RequestParam(defaultValue = "20") int size,
            @RequestParam(name = "page", defaultValue = "1") int pageNumber) {
        edu.scnu.campuswall.types.paging.NumberedPageVO<UserModerationEntity> page = users.listUsersPage(admin.id(), keyword, size, pageNumber);
        return new edu.scnu.campuswall.api.dto.admin.NumberedPageResponseDTO<>(page.items().stream().map((UserModerationEntity item) -> new UserResponseDTO(
                item.id(), item.userCode(), item.nickname(), item.banned(), item.createdAt())).toList(),
                page.total());
    }
}

package edu.scnu.campuswall.domain.profile.service.impl;

import edu.scnu.campuswall.domain.admin.service.IAdminAccountService;
import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileModerationRepository;
import edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity;
import edu.scnu.campuswall.domain.profile.service.IProfileModerationService;
import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.types.paging.Pagination;
import org.springframework.stereotype.Service;

@Service
public class ProfileModerationServiceImpl implements IProfileModerationService {
    private final IAdminAccountService admins;
    private final IProfileModerationRepository users;
    public ProfileModerationServiceImpl(IAdminAccountService admins, IProfileModerationRepository users) {
        this.admins = admins;
        this.users = users;
    }
    @Override
    public PageVO<UserModerationEntity> listUsers(String admin, String keyword, int size, PagePositionVO cursor) {
        admins.requireAdmin(admin);
        Pagination.offset(1, size);
        if (keyword != null && keyword.length() > 100) throw BusinessException.invalid("搜索条件最多 100 字");
        return users.listUsers(keyword == null ? "" : keyword.strip(), size, cursor);
    }
    @Override
    public void setBanned(String admin, String userCode, boolean banned) {
        admins.requireAdmin(admin);
        if (!users.setBanned(userCode, banned)) throw BusinessException.missing("用户不存在");
    }
    @Override
    public edu.scnu.campuswall.types.paging.NumberedPageVO<UserModerationEntity> listUsersPage(String admin, String keyword, int size, int page) {
        admins.requireAdmin(admin);
        Pagination.offset(page, size);
        if (keyword != null && keyword.length() > 100) throw BusinessException.invalid("搜索条件最多 100 字");
        return users.listUsersPage(keyword == null ? "" : keyword.strip(), size, page);
    }
}

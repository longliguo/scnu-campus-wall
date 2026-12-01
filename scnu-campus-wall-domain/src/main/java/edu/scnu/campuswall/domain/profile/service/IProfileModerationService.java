package edu.scnu.campuswall.domain.profile.service;

import edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;

public interface IProfileModerationService {
    PageVO<UserModerationEntity> listUsers(String admin, String keyword, int size, PagePositionVO cursor);
    void setBanned(String admin, String userCode, boolean banned);
    edu.scnu.campuswall.types.paging.NumberedPageVO<UserModerationEntity> listUsersPage(String admin, String keyword, int size, int page);
}

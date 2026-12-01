package edu.scnu.campuswall.domain.profile.adapter.repository;

import edu.scnu.campuswall.domain.profile.model.entity.UserModerationEntity;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;

public interface IProfileModerationRepository {
    PageVO<UserModerationEntity> listUsers(String keyword, int size, PagePositionVO cursor);
    boolean setBanned(String userCode, boolean banned);
    edu.scnu.campuswall.types.paging.NumberedPageVO<UserModerationEntity> listUsersPage(String keyword, int size, int page);
}

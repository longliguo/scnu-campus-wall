package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRemovalRepository;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IUserSessionDao;
import edu.scnu.campuswall.types.exception.BusinessException;
import org.springframework.stereotype.Repository;
import java.util.Objects;

@Repository
public class MysqlProfileRemovalRepository implements IProfileRemovalRepository {
    private final IProfileDao users;
    private final IUserSessionDao sessions;
    public MysqlProfileRemovalRepository(IProfileDao users, IUserSessionDao sessions) {
        this.users = users;
        this.sessions = sessions;
    }
    @Override
    public void lockUser(String user) {
        if (users.getProfileByCode(user, true) == null) throw BusinessException.missing("用户不存在");
    }
    @Override
    public void removeUser(String user) {
        String id = Objects.requireNonNull(users.getUserIdByCode(user));
        sessions.deleteSessionsByUserId(id);
        users.updateUserDeleted(user);
    }
}

package edu.scnu.campuswall.domain.admin.adapter.repository;

import edu.scnu.campuswall.domain.admin.model.entity.AdminAccountEntity;
import java.util.Optional;

public interface IAdminAccountRepository {
    Optional<AdminAccountEntity> findByUsername(String username);
    Optional<AdminAccountEntity> findById(String id);
}

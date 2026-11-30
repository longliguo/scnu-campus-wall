package edu.scnu.campuswall.domain.admin.service;

import edu.scnu.campuswall.domain.admin.model.entity.AdminAccountEntity;
import java.util.Optional;

public interface IAdminAccountService {
    Optional<AdminAccountEntity> findByUsername(String username);
    void requireAdmin(String id);
}

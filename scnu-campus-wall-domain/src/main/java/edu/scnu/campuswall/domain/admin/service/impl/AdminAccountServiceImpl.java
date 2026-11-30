package edu.scnu.campuswall.domain.admin.service.impl;

import edu.scnu.campuswall.domain.admin.adapter.repository.IAdminAccountRepository;
import edu.scnu.campuswall.domain.admin.model.entity.AdminAccountEntity;
import edu.scnu.campuswall.domain.admin.service.IAdminAccountService;
import edu.scnu.campuswall.types.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.util.Optional;

@Service
public class AdminAccountServiceImpl implements IAdminAccountService {
    private final IAdminAccountRepository accounts;
    public AdminAccountServiceImpl(IAdminAccountRepository accounts) { this.accounts = accounts; }
    @Override
    public Optional<AdminAccountEntity> findByUsername(String username) {
        return username == null || username.length() > 64 ? Optional.empty() : accounts.findByUsername(username);
    }
    @Override
    public void requireAdmin(String id) {
        if (id == null || accounts.findById(id).isEmpty()) {
            throw new BusinessException(BusinessException.Kind.FORBIDDEN, "无管理权限");
        }
    }
}

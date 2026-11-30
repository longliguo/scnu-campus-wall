package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.admin.adapter.repository.IAdminAccountRepository;
import edu.scnu.campuswall.domain.admin.model.entity.AdminAccountEntity;
import edu.scnu.campuswall.infrastructure.dao.IAdminAccountDao;
import edu.scnu.campuswall.infrastructure.dao.po.AdminAccountPO;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public class MysqlAdminAccountRepository implements IAdminAccountRepository {
    private final IAdminAccountDao accounts;
    public MysqlAdminAccountRepository(IAdminAccountDao accounts) { this.accounts = accounts; }
    @Override
    public Optional<AdminAccountEntity> findByUsername(String username) { return entity(accounts.getAdminAccountByUsername(username)); }
    @Override
    public Optional<AdminAccountEntity> findById(String id) { return entity(accounts.getAdminAccountById(id)); }
    private Optional<AdminAccountEntity> entity(AdminAccountPO row) {
        return Optional.ofNullable(row).map((AdminAccountPO account) ->
                new AdminAccountEntity(account.getId(), account.getUsername(), account.getPasswordHash()));
    }
}

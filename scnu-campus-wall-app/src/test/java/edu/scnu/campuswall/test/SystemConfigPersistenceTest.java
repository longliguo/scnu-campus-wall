package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.audit.model.valobj.AuditSettingsVO;
import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlAuditPolicyRepository;
import edu.scnu.campuswall.infrastructure.dao.IAuditPolicyDao;
import edu.scnu.campuswall.infrastructure.dao.ISystemConfigDao;
import edu.scnu.campuswall.infrastructure.dao.po.SystemConfigPO;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SystemConfigPersistenceTest {
    @Test void readsIndependentSwitchesAndRejectsMissingOrInvalidConfiguration() {
        ISystemConfigDao config = mock(ISystemConfigDao.class);
        MysqlAuditPolicyRepository repository = new MysqlAuditPolicyRepository(mock(IAuditPolicyDao.class), config);
        SystemConfigPO aliyun = row("audit.aliyun.enabled", "true");
        SystemConfigPO bailian = row("audit.bailian.enabled", "false");
        when(config.listAuditConfigs()).thenReturn(List.of(bailian, aliyun));
        assertEquals(new AuditSettingsVO(true, false), repository.getSettings());
        when(config.listAuditConfigs()).thenReturn(List.of(aliyun));
        assertThrows(IllegalStateException.class, repository::getSettings);
        bailian.setConfigValue("invalid");
        when(config.listAuditConfigs()).thenReturn(List.of(aliyun, bailian));
        assertThrows(IllegalStateException.class, repository::getSettings);
    }

    @Test void savesOnlyAuditSwitches() {
        ISystemConfigDao config = mock(ISystemConfigDao.class);
        MysqlAuditPolicyRepository repository = new MysqlAuditPolicyRepository(mock(IAuditPolicyDao.class), config);
        when(config.listAuditConfigs()).thenReturn(List.of(row("audit.aliyun.enabled", "true"), row("audit.bailian.enabled", "false")));
        repository.saveSettings(new AuditSettingsVO(false, true));
        verify(config).updateSystemConfig("audit.aliyun.enabled", "false");
        verify(config).updateSystemConfig("audit.bailian.enabled", "true");
    }

    private SystemConfigPO row(String key, String value) {
        SystemConfigPO row = new SystemConfigPO();
        row.setConfigKey(key);
        row.setConfigValue(value);
        return row;
    }
}

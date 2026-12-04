package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlAuditRepository;
import edu.scnu.campuswall.infrastructure.dao.IAuditDao;
import edu.scnu.campuswall.infrastructure.dao.ITaskDao;
import edu.scnu.campuswall.infrastructure.dao.po.AuditPO;
import edu.scnu.campuswall.trigger.http.mapper.AuditHttpMapper;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuditSourcePersistenceTest {
    @Test
    void databaseSourceReachesListResponseAndMachineCompletion() {
        IAuditDao dao = mock(IAuditDao.class);
        MysqlAuditRepository repository = new MysqlAuditRepository(dao, mock(ITaskDao.class));
        Instant now = Instant.now();
        AuditPO row = new AuditPO();
        row.setId("audit"); row.setScene("POST"); row.setImagesJson("[]");
        row.setStatus("REJECTED"); row.setSource("BAILIAN");
        when(dao.getAuditForUpdate("audit")).thenReturn(row);
        AuditEntity audit = repository.lockById("audit");
        assertEquals("BAILIAN", audit.source());
        assertEquals("BAILIAN", AuditHttpMapper.record(audit, true).source());
        when(dao.updateAuditProcessingResult("audit", "claim", "REJECTED", null, "BAILIAN", now)).thenReturn(1);
        assertTrue(repository.complete(audit, "claim", now));
    }
}

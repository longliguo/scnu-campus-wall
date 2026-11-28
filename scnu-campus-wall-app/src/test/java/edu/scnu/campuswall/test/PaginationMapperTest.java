package edu.scnu.campuswall.test;

import edu.scnu.campuswall.types.paging.PagePositionVO;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import java.io.InputStream;
import java.time.Instant;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PaginationMapperTest {
    private record PostPageParameters(PagePositionVO cursor, boolean hot, String category, String author,
                                      int limit, long offset) {}

    @Test
    void bindsGenericPriorityToExistingPostPinnedColumnAndRetainsSeekOrdering() throws Exception {
        Configuration configuration = new Configuration();
        String resource = "mybatis/mapper/PostMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(input);
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        PagePositionVO position = new PagePositionVO(1, 42, Instant.parse("2026-11-28T00:00:00.123456Z"), "post");
        PostPageParameters parameters = new PostPageParameters(position, false, null, null, 21, 20L);
        String statement = "edu.scnu.campuswall.infrastructure.dao.IPostDao.listPosts";
        BoundSql sql = configuration.getMappedStatement(statement).getBoundSql(parameters);
        assertTrue(sql.getSql().contains("p.is_pinned"));
        assertTrue(sql.getSql().contains("p.is_pinned DESC, p.pin_order DESC, p.create_time DESC, p.id DESC"));
        assertFalse(sql.getSql().contains("OFFSET"));
        assertEquals(List.of("cursor.priority", "cursor.priority", "cursor.rank", "cursor.rank",
                        "cursor.time", "cursor.time", "cursor.id", "limit"),
                sql.getParameterMappings().stream().map(ParameterMapping::getProperty).toList());
        assertEquals(1, configuration.newMetaObject(parameters).getValue("cursor.priority"));
        assertEquals(position.time(), configuration.newMetaObject(parameters).getValue("cursor.time"));
        BoundSql first = configuration.getMappedStatement(statement)
                .getBoundSql(new PostPageParameters(null, false, null, null, 21, 0L));
        assertTrue(first.getSql().contains("OFFSET"));
        assertEquals(List.of("limit", "offset"),
                first.getParameterMappings().stream().map(ParameterMapping::getProperty).toList());
    }
}

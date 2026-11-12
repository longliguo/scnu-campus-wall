package edu.scnu.campuswall.infrastructure.dao;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;


@Component
@Profile("local")
public class CampusJdbc {
    private final JdbcClient client;

    public CampusJdbc(JdbcTemplate template) {
        this.client = JdbcClient.create(template);
    }

    public JdbcClient.StatementSpec sql(String sql, Object... args) {
        return client.sql(sql).params(args);
    }

    public String insert(String sql, Object... args) {
        String id = java.util.UUID.randomUUID().toString();
        var parameters = new Object[args.length + 1];
        parameters[0] = id;
        System.arraycopy(args, 0, parameters, 1, args.length);
        sql(sql, parameters).update();
        return id;
    }
    public String userId(String code) {
        return sql("SELECT id FROM campus_user WHERE user_code = ?", code).query(String.class).single();
    }

    public String mediaId(String url) {
        if (url == null || url.isEmpty()) return null;
        return sql("SELECT id FROM media_object WHERE media_code = ? AND status = 'ready'",
                url.substring("/api/v1/media/".length())).query(String.class).single();
    }

    public static String imageUrl(String code) {
        return code == null ? "" : "/api/v1/media/" + code;
    }
}

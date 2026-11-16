package edu.scnu.campuswall.infrastructure.dao;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;


@Component
@Profile("local")
public class CampusIds {
    private final ICommonDao common;

    public CampusIds(ICommonDao common) {
        this.common = common;
    }

    public String userId(String code) {
        return java.util.Objects.requireNonNull(common.userId(code));
    }

    public String mediaId(String url) {
        if (url == null || url.isEmpty()) return null;
        return java.util.Objects.requireNonNull(common.mediaId(url.substring("/api/v1/media/".length())));
    }

    public static String imageUrl(String code) {
        return code == null ? "" : "/api/v1/media/" + code;
    }
}

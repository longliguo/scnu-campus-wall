package edu.scnu.campuswall.infrastructure.dao;

import org.springframework.stereotype.Component;


@Component
public class CampusIds {
    private final IProfileDao profiles;
    private final IMediaDao media;

    public CampusIds(IProfileDao profiles, IMediaDao media) {
        this.profiles = profiles;
        this.media = media;
    }

    public String userId(String code) {
        return java.util.Objects.requireNonNull(profiles.getUserIdByCode(code));
    }

    public String mediaId(String code) {
        if (code == null || code.isEmpty()) return null;
        return java.util.Objects.requireNonNull(media.getReadyMediaIdByCode(code));
    }

}

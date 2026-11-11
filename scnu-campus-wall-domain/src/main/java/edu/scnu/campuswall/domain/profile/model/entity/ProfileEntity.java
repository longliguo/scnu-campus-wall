package edu.scnu.campuswall.domain.profile.model.entity;

public record ProfileEntity(String id, String nickname, String avatar, String verification, String role) {
    public ProfileEntity withDetails(String name, String image) {
        return new ProfileEntity(id, name, image, verification, role);
    }

    public ProfileEntity verifyAs(String identity) {
        return new ProfileEntity(id, nickname, avatar, "verified", identity);
    }
}

package edu.scnu.campuswall.domain.profile.adapter.repository;

public interface IProfileRemovalRepository {
    void lockUser(String user);
    void removeUser(String user);
}

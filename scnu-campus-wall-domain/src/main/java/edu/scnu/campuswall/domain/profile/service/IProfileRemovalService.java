package edu.scnu.campuswall.domain.profile.service;

public interface IProfileRemovalService {
    void lockUsers(java.util.List<String> users);
    void lockUser(String user);
    void removeUser(String user);
}

package edu.scnu.campuswall.domain.profile.service.impl;

import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRemovalRepository;
import edu.scnu.campuswall.domain.profile.service.IProfileRemovalService;
import org.springframework.stereotype.Service;

@Service
public class ProfileRemovalServiceImpl implements IProfileRemovalService {
    private final IProfileRemovalRepository repository;
    public ProfileRemovalServiceImpl(IProfileRemovalRepository repository) { this.repository = repository; }
    @Override
    public void lockUsers(java.util.List<String> users) {
        users.stream().distinct().sorted().forEach(repository::lockUser);
    }

    @Override
    public void lockUser(String user) { repository.lockUser(user); }

    @Override
    public void removeUser(String user) { repository.removeUser(user); }
}

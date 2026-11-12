package edu.scnu.campuswall.trigger.http;

import edu.scnu.campuswall.api.dto.ProfileDTO;
import edu.scnu.campuswall.api.dto.ProfileRequestDTO.*;
import edu.scnu.campuswall.domain.post.service.MediaService;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.domain.profile.service.ProfileService;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile({"local", "test-memory"})
@RequestMapping("/api/v1")
public class ProfileController {
    private final ProfileService profiles;
    private final MediaService media;

    public ProfileController(ProfileService profiles, MediaService media) {
        this.profiles = profiles;
        this.media = media;
    }

    @PostMapping("/dev/sessions")
    public LoginResponseDTO login(@RequestBody LoginRequestDTO request) {
        return new LoginResponseDTO(profiles.login(request.account()));
    }

    @GetMapping("/me")
    public ProfileDTO get(@RequestHeader(name = "Authorization", required = false) String authorization) {
        return dto(profiles.get(profiles.requireUser(authorization)));
    }

    @RequestMapping(path = "/me", method = {RequestMethod.PATCH, RequestMethod.PUT})
    public ProfileDTO update(@RequestHeader(name = "Authorization", required = false) String authorization,
                             @RequestBody UpdateRequestDTO request) {
        String user = profiles.requireUser(authorization);
        if (request.avatar() != null && !request.avatar().isEmpty()) media.requireOwner(request.avatar(), user);
        return dto(profiles.update(user, request.nickname(), request.avatar()));
    }

    @PostMapping("/me/verification")
    public ProfileDTO verify(@RequestHeader(name = "Authorization", required = false) String authorization,
                             @RequestBody VerificationRequestDTO request) {
        return dto(profiles.verify(profiles.requireUser(authorization), request.role(), request.sample(), request.accepted()));
    }

    private static ProfileDTO dto(ProfileEntity profile) {
        return new ProfileDTO(profile.id(), profile.nickname(), profile.avatar(), profile.verification(), profile.role());
    }
}

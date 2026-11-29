package edu.scnu.campuswall.trigger.http;

import edu.scnu.campuswall.trigger.http.mapper.MediaHttpMapper;

import edu.scnu.campuswall.api.dto.SessionDTO.LoginRequestDTO;
import edu.scnu.campuswall.api.dto.SessionDTO.LoginResponseDTO;
import edu.scnu.campuswall.api.dto.ProfileDTO.ProfileResponseDTO;
import edu.scnu.campuswall.api.dto.ProfileDTO.UpdateProfileRequestDTO;
import edu.scnu.campuswall.api.dto.ProfileDTO.VerifyProfileRequestDTO;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import edu.scnu.campuswall.domain.profile.service.ISessionService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class ProfileController {
    private final IProfileService profiles;
    private final ISessionService sessions;

    private final BearerTokenHttpResolver session;

    public ProfileController(IProfileService profiles, BearerTokenHttpResolver session, ISessionService sessions) {
        this.session = session;
        this.sessions = sessions;
        this.profiles = profiles;
    }

    @PostMapping("/dev/sessions")
    public LoginResponseDTO login(@RequestBody LoginRequestDTO request) {
        return new LoginResponseDTO(sessions.login(request.account()));
    }

    @GetMapping("/me")
    public ProfileResponseDTO get(@RequestHeader(name = "Authorization", required = false) String authorization) {
        return dto(profiles.get(session.requireUser(authorization)));
    }

    @RequestMapping(path = "/me", method = {RequestMethod.PATCH, RequestMethod.PUT})
    public ProfileResponseDTO update(@RequestHeader(name = "Authorization", required = false) String authorization,
                             @RequestBody UpdateProfileRequestDTO request) {
        String user = session.requireUser(authorization);
        return dto(profiles.update(user, request.nickname(), MediaHttpMapper.id(request.avatar())));
    }

    @PostMapping("/me/verification")
    public ProfileResponseDTO verify(@RequestHeader(name = "Authorization", required = false) String authorization,
                             @RequestBody VerifyProfileRequestDTO request) {
        return dto(profiles.verify(session.requireUser(authorization), request.role(), request.sample(), Boolean.TRUE.equals(request.accepted())));
    }

    private static ProfileResponseDTO dto(ProfileEntity profile) {
        return new ProfileResponseDTO(profile.id(), profile.nickname(), MediaHttpMapper.url(profile.avatar()), profile.verification(), profile.role());
    }
}

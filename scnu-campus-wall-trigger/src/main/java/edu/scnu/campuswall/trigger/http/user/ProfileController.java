package edu.scnu.campuswall.trigger.http.user;

import edu.scnu.campuswall.trigger.http.mapper.MediaHttpMapper;

import edu.scnu.campuswall.api.dto.user.SessionDTO.LoginRequestDTO;
import edu.scnu.campuswall.api.dto.user.SessionDTO.LoginResponseDTO;
import edu.scnu.campuswall.api.dto.user.ProfileDTO.ProfileResponseDTO;
import edu.scnu.campuswall.api.dto.user.ProfileDTO.UpdateProfileRequestDTO;
import edu.scnu.campuswall.api.dto.user.ProfileDTO.VerifyProfileRequestDTO;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import edu.scnu.campuswall.domain.profile.service.ISessionService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class ProfileController {
    private final edu.scnu.campuswall.cases.audit.IContentAuditCase audits;
    private final IProfileService profiles;
    private final ISessionService sessions;

    private final BearerTokenHttpResolver session;

    public ProfileController(IProfileService profiles, BearerTokenHttpResolver session, ISessionService sessions, edu.scnu.campuswall.cases.audit.IContentAuditCase audits) {
        this.audits = audits;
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
    public edu.scnu.campuswall.api.dto.user.AuditReceiptDTO update(@RequestHeader(name = "Authorization", required = false) String authorization,
                             @RequestBody UpdateProfileRequestDTO request) {
        String user = session.requireUser(authorization);
        String avatar = request.avatar() == null ? profiles.get(user).avatar() : MediaHttpMapper.id(request.avatar());
        return edu.scnu.campuswall.trigger.http.mapper.AuditHttpMapper.receipt(audits.submit(user, "PROFILE", request.nickname(),
                avatar == null || avatar.isEmpty() ? java.util.List.of() : java.util.List.of(avatar), "", "", "", "", ""));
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

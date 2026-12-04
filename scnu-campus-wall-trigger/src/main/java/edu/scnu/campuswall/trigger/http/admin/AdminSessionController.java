package edu.scnu.campuswall.trigger.http.admin;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import edu.scnu.campuswall.api.dto.admin.AdminSessionDTO;

@RestController
@RequestMapping("/api/admin/v1")
public class AdminSessionController {
    @GetMapping("/csrf")
    public AdminSessionDTO.CsrfResponseDTO csrf(CsrfToken token) {
        return new AdminSessionDTO.CsrfResponseDTO(token.getHeaderName(), token.getToken());
    }
    @GetMapping("/me")
    public AdminSessionDTO.AdminResponseDTO me(@AuthenticationPrincipal AdminPrincipal principal) {
        return new AdminSessionDTO.AdminResponseDTO(principal.getUsername());
    }
}

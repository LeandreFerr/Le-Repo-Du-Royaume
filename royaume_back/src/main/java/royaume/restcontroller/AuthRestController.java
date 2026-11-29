package royaume.restcontroller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import royaume.dto.request.AuthRequest;
import royaume.dto.response.AuthResponse;
import royaume.service.UtilisateurService;

@RestController
@RequestMapping("/api/auth")
public class AuthRestController {

    private final UtilisateurService utilisateurService;

    public AuthRestController(UtilisateurService utilisateurService) {
        this.utilisateurService = utilisateurService;
    }

    @PostMapping
    public ResponseEntity<AuthResponse> auth(@Valid @RequestBody AuthRequest request) {
        return ResponseEntity.ok(utilisateurService.authentifier(request));
    }
}
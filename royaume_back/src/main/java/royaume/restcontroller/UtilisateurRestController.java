package royaume.restcontroller;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;
import royaume.dto.request.InscriptionRequest;
import royaume.dto.response.UtilisateurResponse;
import royaume.service.UtilisateurService;

@RestController
@RequestMapping("/api/utilisateurs")
public class UtilisateurRestController {

    private final UtilisateurService utilisateurService;

    public UtilisateurRestController(UtilisateurService utilisateurService) {
        this.utilisateurService = utilisateurService;
    }

    @PostMapping
    public ResponseEntity<UtilisateurResponse> inscrire(@Valid @RequestBody InscriptionRequest request) {
        UtilisateurResponse response = utilisateurService.inscrire(request);
        return ResponseEntity.created(URI.create("/api/utilisateurs/" + response.id())).body(response);
    }

    @PostMapping("/{id}/logout")
    public ResponseEntity<Void> logout(@PathVariable Integer id, Authentication authentication) {
        verifierProprietaire(id, authentication, false);
        utilisateurService.logout(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    public ResponseEntity<UtilisateurResponse> getUtilisateurById(
            @PathVariable Integer id, Authentication authentication) {
        verifierProprietaire(id, authentication, true);
        return ResponseEntity.ok(utilisateurService.getUtilisateurById(id));
    }

    /**
     * authentication.getName() = subject du JWT = id de l'utilisateur connecté.
     * Si adminAutorise, un admin peut agir sur n'importe quel utilisateur.
     */
    private void verifierProprietaire(Integer id, Authentication authentication, boolean adminAutorise) {
        boolean proprietaire = id.toString().equals(authentication.getName());
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        if (!proprietaire && !(adminAutorise && admin)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Action interdite.");
        }
    }
}
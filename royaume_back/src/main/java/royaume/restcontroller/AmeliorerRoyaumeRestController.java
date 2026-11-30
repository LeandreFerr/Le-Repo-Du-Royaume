
package royaume.restcontroller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import royaume.dto.response.AmeliorerRoyaumeResponse;
import royaume.service.AmeliorerRoyaumeService;
import royaume.service.AutorisationService;

@RestController
@RequestMapping("/api/royaumes")
public class AmeliorerRoyaumeRestController {

    private final AmeliorerRoyaumeService service;
    private final AutorisationService autorisationService;

    public AmeliorerRoyaumeRestController(
        AmeliorerRoyaumeService service,
        AutorisationService autorisationService
    ) {
        this.service = service;
        this.autorisationService = autorisationService;
    }

    // Informations nécessaires à l'amélioration
    @GetMapping("/{id}/prochain-palier")
    public ResponseEntity<AmeliorerRoyaumeResponse> prochainPalier(
        @PathVariable Integer id
    ) {
        return ResponseEntity.ok(
            service.obtenirInformationsAmelioration(id)
        );
    }

    // Amélioration effective du royaume
    @PostMapping("/{id}/ameliorer")
    public ResponseEntity<?> ameliorer(
        @PathVariable Integer id,
        Authentication authentication
    ) {

        autorisationService.verifierProprietaireRoyaume(id, authentication);

        boolean succes = service.ameliorerRoyaume(id);

        if (!succes) {
            return ResponseEntity.badRequest()
                .body("Population ou ressources insuffisantes pour améliorer le royaume.");
        }

        return ResponseEntity.ok(
            "Félicitations ! Votre royaume a gagné un niveau."
        );
    }
}


package royaume.restcontroller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.constraints.Positive;
import royaume.dto.response.ChantierConstructionResponse;
import royaume.service.AutorisationService;
import royaume.service.ChantierService;

@RestController
@Validated
@RequestMapping("/api/chantiers")
public class ChantierRestController {

    private final ChantierService chantierService;
    private final AutorisationService autorisationService;

    public ChantierRestController(
            ChantierService chantierService,
            AutorisationService autorisationService) {
        this.chantierService = chantierService;
        this.autorisationService = autorisationService;
    }

    @GetMapping
    public ResponseEntity<List<ChantierConstructionResponse>>
            trouverTous() {

        return ResponseEntity.ok(
            chantierService.trouverTous()
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<ChantierConstructionResponse>
            trouverParId(
                @PathVariable @Positive Integer id) {

        return ResponseEntity.ok(
            chantierService.trouverParId(id)
        );
    }

    @GetMapping("/batiment/{batimentId}")
    public ResponseEntity<ChantierConstructionResponse>
            trouverParBatiment(
                @PathVariable @Positive Integer batimentId) {

        return ResponseEntity.ok(
            chantierService.trouverParBatimentId(batimentId)
        );
    }

    @PatchMapping("/{id}/ouvriers/ajouter")
    public ResponseEntity<ChantierConstructionResponse>
            ajouterOuvriers(
                @PathVariable @Positive Integer id,
                @RequestParam @Positive int nombre,
                Authentication authentication) {

        autorisationService.verifierProprietaireRoyaume(
            chantierService.trouverRoyaumeIdParChantier(id),
            authentication
        );

        return ResponseEntity.ok(
            chantierService.ajouterOuvriers(id, nombre)
        );
    }

    @PatchMapping("/{id}/ouvriers/retirer")
    public ResponseEntity<ChantierConstructionResponse>
            retirerOuvriers(
                @PathVariable @Positive Integer id,
                @RequestParam @Positive int nombre,
                Authentication authentication) {

        autorisationService.verifierProprietaireRoyaume(
            chantierService.trouverRoyaumeIdParChantier(id),
            authentication
        );

        return ResponseEntity.ok(
            chantierService.retirerOuvriers(id, nombre)
        );
    }


@GetMapping("/royaume/{royaumeId}")
public ResponseEntity<List<ChantierConstructionResponse>>
        trouverParRoyaume(
            @PathVariable @Positive Integer royaumeId) {

    return ResponseEntity.ok(
        chantierService.trouverParRoyaumeId(royaumeId)
    );
}

}

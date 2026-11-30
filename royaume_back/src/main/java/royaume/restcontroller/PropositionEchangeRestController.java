
package royaume.restcontroller;

import java.util.List;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import royaume.dto.request.PropositionEchangeRequest;
import royaume.dto.response.PropositionEchangeResponse;
import royaume.model.PropositionEchange;
import royaume.model.QuantiteRessource;
import royaume.service.AutorisationService;
import royaume.service.PropositionEchangeService;

@RestController
@RequestMapping("/api/propositions-echange")
public class PropositionEchangeRestController {

    private final PropositionEchangeService propositionService;
    private final AutorisationService autorisationService;

    public PropositionEchangeRestController(
            PropositionEchangeService propositionService,
            AutorisationService autorisationService) {

        this.propositionService = propositionService;
        this.autorisationService = autorisationService;
    }

    // =========================================
    // PROPOSER UN ECHANGE AU ROYAUME ID 2
    // =========================================

    @PostMapping
public ResponseEntity<PropositionEchangeResponse> creerProposition(
        @RequestBody PropositionEchangeRequest request,
        Authentication authentication) {

        autorisationService.verifierProprietaireRoyaume(request.expediteurId(), authentication);

        QuantiteRessource offerte = new QuantiteRessource(
            request.offerte().quantite(),
            request.offerte().ressource()
        );

        QuantiteRessource demandee = new QuantiteRessource(
            request.demandee().quantite(),
            request.demandee().ressource()
        );
    PropositionEchange echange =
        propositionService.creerProposition(
            request.expediteurId(),
            request.destinataireId(),
            offerte,
            demandee
        );

    PropositionEchangeResponse response =
        propositionService.convertirEnResponse(echange);

    return ResponseEntity.status(HttpStatus.CREATED)
        .body(response);
}

    // =========================================
    // RECUPERER LES PROPOSITIONS DU ROYAUME
    // =========================================

    @GetMapping("/destinataire/{id}")
    public ResponseEntity<List<PropositionEchangeResponse>>
            recupererPropositionsDestinataire(
                    @PathVariable Integer id) {

        return ResponseEntity.ok(
            propositionService.recupererPropositionsDestinataire(id)
        );
    }

    // =========================================
// ACCEPTER UNE PROPOSITION
// =========================================

@PatchMapping("/{id}/accepter")
public ResponseEntity<PropositionEchangeResponse> accepter(
        @PathVariable Integer id,
        Authentication authentication) {

    autorisationService.verifierProprietaireRoyaume(
        propositionService.trouverDestinataireIdParProposition(id),
        authentication
    );

    PropositionEchange proposition =
        propositionService.accepterProposition(id);

    return ResponseEntity.ok(
        propositionService.convertirEnResponse(proposition)
    );
}


// =========================================
// REFUSER UNE PROPOSITION
// =========================================

@PatchMapping("/{id}/refuser")
public ResponseEntity<PropositionEchangeResponse> refuser(
        @PathVariable Integer id,
        Authentication authentication) {

    autorisationService.verifierProprietaireRoyaume(
        propositionService.trouverDestinataireIdParProposition(id),
        authentication
    );

    PropositionEchange proposition =
        propositionService.refuserProposition(id);

    return ResponseEntity.ok(
        propositionService.convertirEnResponse(proposition)
    );
}
}

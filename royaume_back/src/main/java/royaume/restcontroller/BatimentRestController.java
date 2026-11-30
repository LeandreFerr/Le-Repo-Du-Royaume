
package royaume.restcontroller;
import java.util.List;

import org.hibernate.Hibernate;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import royaume.dto.request.AmeliorationBatimentRequest;
import royaume.dto.request.BatimentProductionRequest;
import royaume.dto.request.MaisonRequest;
import royaume.dto.request.ReparationBatimentRequest;
import royaume.dto.response.AmeliorationBatimentResponse;
import royaume.dto.response.BatimentResponse;
import royaume.dto.response.ModeleBatimentResponse;
import royaume.dto.response.ReparationBatimentResponse;
import royaume.model.batiment.Batiment;
import royaume.model.batiment.BatimentProduction;
import royaume.model.batiment.Chateau;
import royaume.model.batiment.Maison;
import royaume.service.AutorisationService;
import royaume.service.BatimentService;

@RestController
@Validated
@RequestMapping("/api/batiments")
public class BatimentRestController {

    private final BatimentService batimentService;
    private final AutorisationService autorisationService;

    public BatimentRestController(
            BatimentService batimentService,
            AutorisationService autorisationService) {
        this.batimentService = batimentService;
        this.autorisationService = autorisationService;
    }

    // =========================================
    // RECUPERATION
    // =========================================

    @GetMapping("/{id}")
    public ResponseEntity<BatimentResponse> trouverParId(
            @PathVariable @Positive Integer id) {

        return ResponseEntity.ok(
            convertirEnResponse(batimentService.trouverParId(id))
        );
    }

    // =========================================
    // CONSTRUCTION MAISON
    // =========================================

    @PostMapping("/maisons")
    public ResponseEntity<BatimentResponse> construireMaison(
            @Valid @RequestBody MaisonRequest request,
            Authentication authentication) {

        autorisationService.verifierProprietaireRoyaume(request.royaumeId(), authentication);

        Maison maison = batimentService.creerMaison(
            request.royaumeId(),
            null,
            request.nom(),
            request.ouvriersAssignes()
        );

        return ResponseEntity.ok(convertirEnResponse(maison));
    }

    // =========================================
    // CONSTRUCTION PRODUCTION
    // =========================================

    @PostMapping("/production")
    public ResponseEntity<BatimentResponse> construireProduction(
            @Valid @RequestBody BatimentProductionRequest request,
            Authentication authentication) {

        autorisationService.verifierProprietaireRoyaume(request.royaumeId(), authentication);

        BatimentProduction batiment =
            batimentService.creerBatimentProduction(
                request.royaumeId(),
                null,
                request.nom(),
                request.pointsDeVie(),
                request.typeRessource(),
                request.productionBaseHeure(),
                request.ouvriersAssignes()
            );

        return ResponseEntity.ok(convertirEnResponse(batiment));
    }

    // =========================================
    // AMELIORATION
    // =========================================

    @PostMapping("/{id}/ameliorer")
    public ResponseEntity<BatimentResponse> ameliorer(
            @PathVariable @Positive Integer id,
            @Valid @RequestBody AmeliorationBatimentRequest request,
            Authentication authentication) {

        autorisationService.verifierProprietaireRoyaume(
            batimentService.trouverRoyaumeIdParBatiment(id),
            authentication
        );

        Batiment batiment = batimentService.ameliorerBatiment(
            id,
            request.ouvriersAssignes()
        );

        return ResponseEntity.ok(convertirEnResponse(batiment));
    }

    // =========================================
    // REPARATION
    // =========================================

    @PostMapping("/{id}/reparer")
    public ResponseEntity<BatimentResponse> reparer(
            @PathVariable @Positive Integer id,
            @Valid @RequestBody ReparationBatimentRequest request,
            Authentication authentication) {

        autorisationService.verifierProprietaireRoyaume(
            batimentService.trouverRoyaumeIdParBatiment(id),
            authentication
        );

        Batiment batiment = batimentService.reparerBatiment(
            id,
            request.montant(),
            request.ouvriersAssignes()
        );

        return ResponseEntity.ok(convertirEnResponse(batiment));
    }

    // =========================================
    // CONVERSION DTO
    // =========================================

private BatimentResponse convertirEnResponse(Batiment b) {

    Batiment reel = (Batiment) Hibernate.unproxy(b);

    BatimentProduction prod =
        reel instanceof BatimentProduction bp ? bp : null;

    Maison maison =
        reel instanceof Maison m ? m : null;

    Chateau chateau =
        reel instanceof Chateau c ? c : null;

    // Déterminer le type du bâtiment
    String type;

    if (chateau != null) {
        type = "CHATEAU";
    } else if (maison != null) {
        type = "MAISON";
    } else if (prod != null) {
        type = "PRODUCTION";
    } else {
        throw new IllegalStateException(
            "Type de bâtiment inconnu : " + reel.getClass().getName()
        );
    }

    return new BatimentResponse(
        reel.getId(),
        reel.getNom(),
        type,
        reel.getNiveau(),
        reel.getPointsDeVie(),
        reel.getPointsDeVieMax(),
        reel.isEnConstruction(),
        reel.getMontantReparationEnCours(),
        reel.getRoyaume().getId(),

        prod != null ? prod.getTypeRessource() : null,
        prod != null ? prod.getProductionBaseHeure() : null,

        maison != null ? maison.getBonusPropre() : null,

        chateau != null ? chateau.getNiveauPalierDebloque() : null,
        chateau != null ? chateau.getBonusDefenseRoyaume() : null
    );
}

    // =========================================
    // CATALOGUE DES BATIMENTS
    // =========================================
@GetMapping("/catalogue/{royaumeId}")
public ResponseEntity<List<ModeleBatimentResponse>> getCatalogue(
        @PathVariable @Positive Integer royaumeId) {

    return ResponseEntity.ok(
        batimentService.getCatalogueBatiments(royaumeId)
    );
}
    // =========================================
    // PREVISUALISATION AMELIORATION
    // =========================================

    @GetMapping("/{id}/amelioration")
    public ResponseEntity<AmeliorationBatimentResponse> getAmelioration(
            @PathVariable @Positive Integer id) {

        return ResponseEntity.ok(
            batimentService.getAmeliorationBatiment(id)
        );
    }

    // =========================================
    // PREVISUALISATION REPARATION
    // =========================================

    @GetMapping("/{id}/reparation")
    public ResponseEntity<ReparationBatimentResponse> getReparation(
            @PathVariable @Positive Integer id) {

        return ResponseEntity.ok(
            batimentService.getReparationBatiment(id)
        );
    }
}
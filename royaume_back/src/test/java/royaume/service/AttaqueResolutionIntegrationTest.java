package royaume.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import royaume.dao.IDAOAttaque;
import royaume.dao.IDAOCarte;
import royaume.dao.IDAOPartie;
import royaume.dao.IDAOPopulation;
import royaume.dao.IDAORoyaume;
import royaume.dto.request.LancerAttaqueRequest;
import royaume.dto.response.AttaqueResponse;
import royaume.model.Carte;
import royaume.model.Partie;
import royaume.model.QuantiteRessource;
import royaume.model.Ressource;
import royaume.model.Royaume;
import royaume.model.militaire.Attaque;
import royaume.model.militaire.ContingentTroupe;
import royaume.model.militaire.StatutAttaque;
import royaume.model.militaire.TypeTroupe;
import royaume.model.peuple.Population;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Transactional
class AttaqueResolutionIntegrationTest {

    @Autowired
    private AttaqueService attaqueService;
    @Autowired
    private IDAORoyaume royaumeDAO;
    @Autowired
    private IDAOPopulation populationDAO;
    @Autowired
    private IDAOPartie partieDAO;
    @Autowired
    private IDAOCarte carteDAO;
    @Autowired
    private IDAOAttaque attaqueDAO;

    private Royaume attaquant;
    private Royaume defenseur;
    private Partie partie;

    @BeforeEach
    void setUp() {
        Population peuple = populationDAO.findAll().get(0);
        attaquant = new Royaume(null, "AttaquantInt", peuple);
        attaquant.ajouterTroupes(TypeTroupe.CAVALIER, 10);
        attaquant.setPopulationMilitaire(10);
        attaquant = royaumeDAO.saveAndFlush(attaquant);

        defenseur = new Royaume(null, "DefenseurInt", peuple);
        defenseur = royaumeDAO.saveAndFlush(defenseur);

        partie = new Partie("PartieAttInt", 1.0, 4);
        partie.inscrireRoyaume(attaquant);
        partie.inscrireRoyaume(defenseur);
        partie.demarrer();
        partie = partieDAO.saveAndFlush(partie);

        Carte carte = new Carte();
        carte.setPartie(partie);
        carte.genererEmplacements(4);
        carte.placerRoyaume(attaquant);
        carte.placerRoyaume(defenseur);
        carteDAO.saveAndFlush(carte);
    }

    private int stock(Royaume r, Ressource res) {
        return r.getRessources().stream()
            .filter(q -> q.getRessource() == res)
            .mapToInt(QuantiteRessource::getQuantite)
            .sum();
    }

    @Test
    void traiterAttaqueSiEchue_resoutCombatPuisRetour() {
        int orInitialAttaquant = stock(attaquant, Ressource.OR);

        AttaqueResponse lancee = attaqueService.lancer(
            new LancerAttaqueRequest(attaquant.getId(), defenseur.getId(), Map.of(TypeTroupe.CAVALIER, 10))
        );
        assertEquals(StatutAttaque.ALLER, lancee.statut());
        assertEquals(
            0,
            royaumeDAO.findById(attaquant.getId()).orElseThrow().getGarnison()
                .stream().mapToInt(ContingentTroupe::getQuantite).sum()
        );

        Attaque entite = attaqueDAO.findById(lancee.id()).orElseThrow();
        assertFalse(attaqueService.traiterAttaqueSiEchue(entite.getId(), entite.getDateDepart().plusSeconds(1)));

        // Impact atteint -> passage en RETOUR + pillage
        assertTrue(attaqueService.traiterAttaqueSiEchue(entite.getId(), entite.getDateImpact()));
        Attaque apresImpact = attaqueDAO.findById(entite.getId()).orElseThrow();
        assertEquals(StatutAttaque.RETOUR, apresImpact.getStatut());
        assertTrue(apresImpact.isVictoireAttaquant());
        assertFalse(apresImpact.getButin().isEmpty());

        // Retour atteint -> TERMINEE + troupes & butin crédités
        assertTrue(attaqueService.traiterAttaqueSiEchue(entite.getId(), apresImpact.getDateRetourPrevue()));
        Attaque apresRetour = attaqueDAO.findById(entite.getId()).orElseThrow();
        assertEquals(StatutAttaque.TERMINEE, apresRetour.getStatut());

        Royaume attaquantFinal = royaumeDAO.findById(attaquant.getId()).orElseThrow();
        assertEquals(10, attaquantFinal.getGarnison().get(0).getQuantite());
        assertTrue(stock(attaquantFinal, Ressource.OR) > orInitialAttaquant);
    }

    @Test
    void lancer_diviseTempsTrajetParVitesseJeuDeLaPartie() {
        AttaqueResponse vitesse1 = attaqueService.lancer(
            new LancerAttaqueRequest(attaquant.getId(), defenseur.getId(), Map.of(TypeTroupe.CAVALIER, 10))
        );

        partie.setVitesseJeu(20.0);
        partieDAO.saveAndFlush(partie);

        Royaume attaquantRech = royaumeDAO.findById(attaquant.getId()).orElseThrow();
        attaquantRech.ajouterTroupes(TypeTroupe.CAVALIER, 10);
        royaumeDAO.saveAndFlush(attaquantRech);

        AttaqueResponse vitesse20 = attaqueService.lancer(
            new LancerAttaqueRequest(attaquant.getId(), defenseur.getId(), Map.of(TypeTroupe.CAVALIER, 10))
        );

        long secV1 = vitesse1.tempsTrajet().getSeconds();
        long secV20 = vitesse20.tempsTrajet().getSeconds();
        assertTrue(secV1 < 3600, "À vitesse 1, le trajet doit rester inférieur à 1h (quelques minutes).");
        assertEquals(Math.max(1L, Math.round((double) secV1 / 20.0)), secV20, 1L);
        assertTrue(secV20 < secV1 / 10);
    }
}

package royaume.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import royaume.dao.IDAOPartie;
import royaume.dao.IDAOPopulation;
import royaume.dao.IDAORoyaume;
import royaume.model.OffreMarche;
import royaume.model.Partie;
import royaume.model.QuantiteRessource;
import royaume.model.Ressource;
import royaume.model.Royaume;
import royaume.model.StatutOffre;
import royaume.model.peuple.Population;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Transactional
class MarcheServiceTest {

    @Autowired
    private MarcheService marcheService;
    @Autowired
    private IDAORoyaume royaumeDAO;
    @Autowired
    private IDAOPopulation populationDAO;
    @Autowired
    private IDAOPartie partieDAO;

    private Royaume vendeur;
    private Royaume acheteurMemePartie;
    private Royaume acheteurAutrePartie;

    @BeforeEach
    void setUp() {
        Population peuple = populationDAO.findAll().get(0);
        vendeur = royaumeDAO.saveAndFlush(new Royaume(null, "VendeurM", peuple));
        acheteurMemePartie = royaumeDAO.saveAndFlush(new Royaume(null, "AcheteurM", peuple));
        acheteurAutrePartie = royaumeDAO.saveAndFlush(new Royaume(null, "AcheteurAutreP", peuple));

        Partie p1 = new Partie("P1", 1.0, 4);
        p1.inscrireRoyaume(vendeur);
        p1.inscrireRoyaume(acheteurMemePartie);
        partieDAO.saveAndFlush(p1);

        Partie p2 = new Partie("P2", 1.0, 4);
        p2.inscrireRoyaume(acheteurAutrePartie);
        partieDAO.saveAndFlush(p2);
    }

    @Test
    void accepterOffre_refuseDoubleAcceptationEtAcheteurEnRuineEtHorsPartie() {
        OffreMarche offre = marcheService.publierOffre(
            vendeur.getId(),
            new QuantiteRessource(50, Ressource.OR),
            new QuantiteRessource(50, Ressource.BOIS)
        );

        // Hors partie -> 409
        ResponseStatusException exHorsPartie = assertThrows(ResponseStatusException.class, () ->
            marcheService.accepterOffre(offre.getId(), acheteurAutrePartie.getId())
        );
        assertEquals(HttpStatus.CONFLICT, exHorsPartie.getStatusCode());

        // Acheteur en ruine -> 409
        acheteurMemePartie.setEnRuine(true);
        royaumeDAO.saveAndFlush(acheteurMemePartie);
        ResponseStatusException exRuine = assertThrows(ResponseStatusException.class, () ->
            marcheService.accepterOffre(offre.getId(), acheteurMemePartie.getId())
        );
        assertEquals(HttpStatus.CONFLICT, exRuine.getStatusCode());

        // Acceptation valide -> CONCLUE
        acheteurMemePartie.setEnRuine(false);
        royaumeDAO.saveAndFlush(acheteurMemePartie);
        marcheService.accepterOffre(offre.getId(), acheteurMemePartie.getId());
        assertEquals(StatutOffre.CONCLUE, marcheService.recupererOffre(offre.getId()).getStatut());

        // Double acceptation -> 409
        ResponseStatusException exDouble = assertThrows(ResponseStatusException.class, () ->
            marcheService.accepterOffre(offre.getId(), acheteurMemePartie.getId())
        );
        assertEquals(HttpStatus.CONFLICT, exDouble.getStatusCode());
    }
}

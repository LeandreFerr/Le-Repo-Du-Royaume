package royaume.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import royaume.dao.IDAOPartie;
import royaume.dao.IDAOPopulation;
import royaume.dao.IDAORoyaume;
import royaume.dao.IDAOUtilisateur;
import royaume.model.Partie;
import royaume.model.QuantiteRessource;
import royaume.model.Ressource;
import royaume.model.Royaume;
import royaume.model.StatutPartie;
import royaume.model.TypeVictoire;
import royaume.model.Utilisateur;
import royaume.model.peuple.Population;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Transactional
class AmeliorerRoyaumeServiceTest {

    @Autowired
    private AmeliorerRoyaumeService ameliorerRoyaumeService;
    @Autowired
    private IDAORoyaume royaumeDAO;
    @Autowired
    private IDAOPopulation populationDAO;
    @Autowired
    private IDAOPartie partieDAO;
    @Autowired
    private IDAOUtilisateur utilisateurDAO;

    @Test
    void ameliorerRoyaumeAuNiveau10_termineLaPartieAvecVainqueur() {
        Population peuple = populationDAO.findAll().get(0);

        Royaume r1 = new Royaume(null, "FuturVainqueur", peuple);
        r1.setNiveau(9);
        r1.setPopulationDisponible(1000);
        r1.setRessources(List.of(
            new QuantiteRessource(2000, Ressource.OR),
            new QuantiteRessource(2000, Ressource.PIERRE),
            new QuantiteRessource(2000, Ressource.BOIS),
            new QuantiteRessource(8000, Ressource.NOURRITURE)
        ));
        r1 = royaumeDAO.saveAndFlush(r1);

        Royaume r2 = royaumeDAO.saveAndFlush(new Royaume(null, "AdversaireNiv", peuple));

        Utilisateur vainqueur = new Utilisateur(
            null, "Champion", "champion@test.fr", "$2b$10$u6zZTg3GfCUBaV4pf3/11e1ctnVCGk0F9sHj5QfrhI5fuPsHp4P3m",
            false, false, r1
        );
        vainqueur = utilisateurDAO.saveAndFlush(vainqueur);

        Partie partie = new Partie("PartieVictoire", 1.0, 4);
        partie.inscrireRoyaume(r1);
        partie.inscrireRoyaume(r2);
        partie.demarrer();
        partie = partieDAO.saveAndFlush(partie);

        boolean ok = ameliorerRoyaumeService.ameliorerRoyaume(r1.getId());

        assertTrue(ok);
        Royaume r1Maj = royaumeDAO.findById(r1.getId()).orElseThrow();
        assertEquals(10, r1Maj.getNiveau());

        Partie partieMaj = partieDAO.findById(partie.getId()).orElseThrow();
        assertEquals(StatutPartie.TERMINEE, partieMaj.getStatut());
        assertEquals(vainqueur.getId(), partieMaj.getVainqueur().getId());
        assertEquals(TypeVictoire.CHATEAU_NIVEAU_10, partieMaj.getTypeVictoire());
    }
}

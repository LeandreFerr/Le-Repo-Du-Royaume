package royaume.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.LocalDateTime;

import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import royaume.dao.IDAOBatiment;
import royaume.dao.IDAOChantierConstruction;
import royaume.dao.IDAOPopulation;
import royaume.dao.IDAORoyaume;
import royaume.model.Ressource;
import royaume.model.Royaume;
import royaume.model.batiment.ChantierConstruction;
import royaume.model.batiment.Maison;
import royaume.model.peuple.Population;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Transactional
class ChantierFinalisationIntegrationTest {

    @Autowired
    private BatimentService batimentService;

    @Autowired
    private ChantierScheduler chantierScheduler;

    @Autowired
    private IDAORoyaume royaumeDAO;

    @Autowired
    private IDAOPopulation populationDAO;

    @Autowired
    private IDAOChantierConstruction chantierDAO;

    @Autowired
    private IDAOBatiment batimentDAO;

    @PersistenceContext
    private EntityManager entityManager;

    private Population peuple;

    @BeforeEach
    void setUp() {
        peuple = populationDAO.findAll().get(0);
    }

    @Test
    void finaliserChantiersTermines_maisonCreation_metAJourBonusMalgreProxyLazy() {
        Royaume royaume = royaumeDAO.saveAndFlush(new Royaume(null, "RoyaumeProxyCrea", peuple));
        Maison maison = batimentService.creerMaison(royaume.getId(), null, "Maison", 2);
        Integer chantierId = maison.getChantier().getId();
        Integer maisonId = maison.getId();

        entityManager.createQuery(
            "UPDATE ChantierConstruction c SET c.dateFinPrevue = :dateFin WHERE c.id = :id"
        )
            .setParameter("dateFin", LocalDateTime.now().minusSeconds(5))
            .setParameter("id", chantierId)
            .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        ChantierConstruction chantierLazy = chantierDAO.findById(chantierId).orElseThrow();
        assertFalse(Hibernate.isInitialized(chantierLazy.getBatiment()));
        entityManager.clear();

        chantierScheduler.finaliserChantiersTermines();
        entityManager.flush();
        entityManager.clear();

        Royaume royaumeRelu = royaumeDAO.findById(royaume.getId()).orElseThrow();
        Maison maisonRelue = (Maison) batimentDAO.findById(maisonId).orElseThrow();

        assertFalse(maisonRelue.isEnConstruction());
        assertEquals(0.12, maisonRelue.getBonusPropre(), 1e-6);
        assertEquals(0.12, royaumeRelu.getBonusCroissance(), 1e-6);
        assertEquals(0, royaumeRelu.getPopulationOuvriere());
    }

    @Test
    void finaliserChantiersTermines_maisonAmelioration_metAJourBonusNiveau2MalgreProxyLazy() {
        Royaume royaume = royaumeDAO.saveAndFlush(new Royaume(null, "RoyaumeProxyUpg", peuple));
        Maison maison = batimentService.creerMaison(royaume.getId(), null, "Maison", 2);
        Integer creationChantierId = maison.getChantier().getId();
        Integer maisonId = maison.getId();

        entityManager.createQuery(
            "UPDATE ChantierConstruction c SET c.dateFinPrevue = :dateFin WHERE c.id = :id"
        )
            .setParameter("dateFin", LocalDateTime.now().minusSeconds(5))
            .setParameter("id", creationChantierId)
            .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        chantierScheduler.finaliserChantiersTermines();
        entityManager.flush();
        entityManager.clear();

        Royaume pretUpgrade = royaumeDAO.findById(royaume.getId()).orElseThrow();
        pretUpgrade.setNiveau(2);
        pretUpgrade.getChateau().ameliorer();
        pretUpgrade.crediterRessources(Ressource.BOIS, 500);
        pretUpgrade.crediterRessources(Ressource.PIERRE, 500);
        pretUpgrade.crediterRessources(Ressource.OR, 500);
        pretUpgrade.crediterRessources(Ressource.NOURRITURE, 500);
        royaumeDAO.saveAndFlush(pretUpgrade);

        batimentService.ameliorerBatiment(maisonId, 2);
        Integer upgradeChantierId = batimentDAO.findById(maisonId).orElseThrow().getChantier().getId();

        entityManager.createQuery(
            "UPDATE ChantierConstruction c SET c.dateFinPrevue = :dateFin WHERE c.id = :id"
        )
            .setParameter("dateFin", LocalDateTime.now().minusSeconds(5))
            .setParameter("id", upgradeChantierId)
            .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        chantierScheduler.finaliserChantiersTermines();
        entityManager.flush();
        entityManager.clear();

        Royaume royaumeRelu = royaumeDAO.findById(royaume.getId()).orElseThrow();
        Maison maisonRelue = (Maison) batimentDAO.findById(maisonId).orElseThrow();

        assertFalse(maisonRelue.isEnConstruction());
        assertEquals(2, maisonRelue.getNiveau());
        assertEquals(400, maisonRelue.getPointsDeVieMax());
        assertEquals(0.24, maisonRelue.getBonusPropre(), 1e-6);
        assertEquals(0.24, royaumeRelu.getBonusCroissance(), 1e-6);
    }

    @Test
    void finaliserChantiersTermines_desynchronisationPopulationOuvriere_libereDefensivementSansBloquer() {
        Royaume royaume = royaumeDAO.saveAndFlush(new Royaume(null, "RoyaumeDesync", peuple));
        Maison maison = batimentService.creerMaison(royaume.getId(), null, "Maison", 3);
        Integer chantierId = maison.getChantier().getId();
        Integer maisonId = maison.getId();

        entityManager.createQuery(
            "UPDATE Royaume r SET r.populationOuvriere = 1 WHERE r.id = :rid"
        )
            .setParameter("rid", royaume.getId())
            .executeUpdate();
        entityManager.createQuery(
            "UPDATE ChantierConstruction c SET c.dateFinPrevue = :dateFin WHERE c.id = :id"
        )
            .setParameter("dateFin", LocalDateTime.now().minusSeconds(5))
            .setParameter("id", chantierId)
            .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        chantierScheduler.finaliserChantiersTermines();
        entityManager.flush();
        entityManager.clear();

        Royaume royaumeRelu = royaumeDAO.findById(royaume.getId()).orElseThrow();
        Maison maisonRelue = (Maison) batimentDAO.findById(maisonId).orElseThrow();

        assertFalse(maisonRelue.isEnConstruction());
        assertEquals(0.12, maisonRelue.getBonusPropre(), 1e-6);
        assertEquals(0, royaumeRelu.getPopulationOuvriere());
        assertEquals(98, royaumeRelu.getPopulationDisponible());
    }
}

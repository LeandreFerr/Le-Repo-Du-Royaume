package royaume.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import royaume.dao.IDAOPopulation;
import royaume.dao.IDAORoyaume;
import royaume.dto.request.EntrainerTroupeRequest;
import royaume.dto.response.ContingentTroupeResponse;
import royaume.dto.response.SessionEntrainementResponse;
import royaume.model.Ressource;
import royaume.model.Royaume;
import royaume.model.militaire.TypeTroupe;
import royaume.model.peuple.Population;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Transactional
class SessionEntrainementIntegrationTest {

    @Autowired
    private SessionEntrainementService sessionEntrainementService;

    @Autowired
    private FormationScheduler formationScheduler;

    @Autowired
    private IDAORoyaume royaumeDAO;

    @Autowired
    private IDAOPopulation populationDAO;

    @PersistenceContext
    private EntityManager entityManager;

    private Royaume royaume;

    @BeforeEach
    void setUp() {
        Population peuple = populationDAO.findAll().get(0);
        royaume = new Royaume(null, "RoyaumeEntrTest", peuple);
        royaume.crediterRessources(Ressource.OR, 500);
        royaume.crediterRessources(Ressource.BOIS, 500);
        royaume.crediterRessources(Ressource.NOURRITURE, 500);
        royaume = royaumeDAO.saveAndFlush(royaume);
    }

    @Test
    void terminerFormation_desynchronisationPopulationEnEntrainement_clampAZeroSansRollback() {
        SessionEntrainementResponse session = sessionEntrainementService.entrainer(
            new EntrainerTroupeRequest(royaume.getId(), TypeTroupe.ARCHER, 5)
        );
        assertEquals(5, royaumeDAO.findById(royaume.getId()).orElseThrow().getPopulationEnEntrainement());

        // Simule une désynchronisation DB (ex. écrasement concurrent) et une échéance passée
        entityManager.createQuery("UPDATE Royaume r SET r.populationEnEntrainement = 0 WHERE r.id = :rid")
            .setParameter("rid", royaume.getId())
            .executeUpdate();
        entityManager.createQuery("UPDATE SessionEntrainement s SET s.dateFinPrevue = :fin WHERE s.id = :sid")
            .setParameter("fin", LocalDateTime.now().minusSeconds(5))
            .setParameter("sid", session.id())
            .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        formationScheduler.finaliserFormationsEchues();
        entityManager.flush();
        entityManager.clear();

        Royaume relu = royaumeDAO.findById(royaume.getId()).orElseThrow();
        assertEquals(0, relu.getPopulationEnEntrainement());
        assertEquals(5, relu.getPopulationMilitaire());
        assertTrue(relu.getGarnison().stream().anyMatch(c -> c.getType() == TypeTroupe.ARCHER && c.getQuantite() == 5));
        assertEquals(1, sessionEntrainementService.sessions(royaume.getId(), true).size());
    }

    @Test
    void sessionsEtGarnison_lectureSeuleNeMutentPasSessionsEchues() {
        SessionEntrainementResponse session = sessionEntrainementService.entrainer(
            new EntrainerTroupeRequest(royaume.getId(), TypeTroupe.ARCHER, 3)
        );

        entityManager.createQuery("UPDATE SessionEntrainement s SET s.dateFinPrevue = :fin WHERE s.id = :sid")
            .setParameter("fin", LocalDateTime.now().minusSeconds(5))
            .setParameter("sid", session.id())
            .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        // Les GET restent purement lecture seule
        List<SessionEntrainementResponse> enCours = sessionEntrainementService.sessions(royaume.getId(), false);
        List<ContingentTroupeResponse> garnisonAvant = sessionEntrainementService.garnison(royaume.getId());
        assertEquals(1, enCours.size());
        assertTrue(garnisonAvant.isEmpty());

        entityManager.flush();
        entityManager.clear();
        Royaume avantScheduler = royaumeDAO.findById(royaume.getId()).orElseThrow();
        assertEquals(3, avantScheduler.getPopulationEnEntrainement());

        // C'est bien FormationScheduler qui finalise
        formationScheduler.finaliserFormationsEchues();
        entityManager.flush();
        entityManager.clear();

        List<SessionEntrainementResponse> terminees = sessionEntrainementService.sessions(royaume.getId(), true);
        List<ContingentTroupeResponse> garnisonApres = sessionEntrainementService.garnison(royaume.getId());
        assertEquals(1, terminees.size());
        assertEquals(3, garnisonApres.stream().mapToInt(ContingentTroupeResponse::quantite).sum());
    }
}

package royaume.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import royaume.dao.IDAOBatiment;
import royaume.dao.IDAOPopulation;
import royaume.dao.IDAORoyaume;
import royaume.dto.response.AmeliorationBatimentResponse;
import royaume.model.QuantiteRessource;
import royaume.model.Ressource;
import royaume.model.Royaume;
import royaume.model.batiment.BatimentProduction;
import royaume.model.batiment.Maison;
import royaume.model.peuple.Population;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Transactional
class BatimentServiceTest {

    @Autowired
    private BatimentService batimentService;

    @Autowired
    private IDAORoyaume royaumeDAO;

    @Autowired
    private IDAOPopulation populationDAO;

    @Autowired
    private IDAOBatiment batimentDAO;

    private Royaume royaume;

    @BeforeEach
    void setUp() {
        Population peuple = populationDAO.findAll().get(0);
        royaume = new Royaume(null, "RoyaumeBatTest", peuple);
        royaume = royaumeDAO.saveAndFlush(royaume);
    }

    private int stock(Royaume r, Ressource type) {
        return r.getRessources().stream()
            .filter(q -> q.getRessource() == type)
            .mapToInt(QuantiteRessource::getQuantite)
            .sum();
    }

    @Test
    void creerMaison_debiteRessourcesEtOuvriers() {
        // Maison coûte 100 BOIS, 50 PIERRE, min 2 ouvriers (stock initial: 200 BOIS, 200 PIERRE, 100 pop)
        Maison maison = batimentService.creerMaison(royaume.getId(), null, "Maison", 3);
        Royaume maj = royaumeDAO.findById(royaume.getId()).orElseThrow();

        assertEquals(100, stock(maj, Ressource.BOIS));
        assertEquals(150, stock(maj, Ressource.PIERRE));
        assertEquals(97, maj.getPopulationDisponible());
        assertEquals(3, maj.getPopulationOuvriere());
        assertEquals(2, maison.getChantier().getOuvriersMinimum());
    }

    @Test
    void creerBatimentProduction_mineDebiteRessources() {
        // Mine coûte 300 BOIS, 200 PIERRE, min 5 ouvriers
        royaume.crediterRessources(Ressource.BOIS, 200); // -> 400 BOIS
        royaumeDAO.saveAndFlush(royaume);

        BatimentProduction mine = batimentService.creerBatimentProduction(
            royaume.getId(), null, "Mine", 500, Ressource.OR, 10, 5
        );
        Royaume maj = royaumeDAO.findById(royaume.getId()).orElseThrow();

        assertEquals(100, stock(maj, Ressource.BOIS));
        assertEquals(0, stock(maj, Ressource.PIERRE));
        assertEquals(95, maj.getPopulationDisponible());
        assertEquals(5, mine.getChantier().getOuvriersMinimum());
    }

    @Test
    void creerBatimentProduction_refuse409SiRessourcesInsuffisantesSansDebiter() {
        // Stock initial 200 BOIS < 300 BOIS requis pour la Mine
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
            batimentService.creerBatimentProduction(
                royaume.getId(), null, "Mine", 500, Ressource.OR, 10, 5
            )
        );

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        Royaume relu = royaumeDAO.findById(royaume.getId()).orElseThrow();
        assertEquals(200, stock(relu, Ressource.BOIS));
        assertEquals(200, stock(relu, Ressource.PIERRE));
        assertEquals(100, relu.getPopulationDisponible());
    }

    @Test
    void creerMaison_refuse400SiOuvriersSousMinimum() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
            batimentService.creerMaison(royaume.getId(), null, "Maison", 1)
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void creerBatimentProduction_refuse409SiDoublonRessource() {
        royaume.crediterRessources(Ressource.BOIS, 500);
        royaume.crediterRessources(Ressource.PIERRE, 500);
        royaumeDAO.saveAndFlush(royaume);

        batimentService.creerBatimentProduction(
            royaume.getId(), null, "Mine", 500, Ressource.OR, 10, 5
        );

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
            batimentService.creerBatimentProduction(
                royaume.getId(), null, "Mine 2", 500, Ressource.OR, 10, 5
            )
        );
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void getAmeliorationBatiment_renvoieNiveauChateauRequisEgalNiveauSuivant() {
        Maison maison = batimentService.creerMaison(royaume.getId(), null, "Maison", 2);
        AmeliorationBatimentResponse resp = batimentService.getAmeliorationBatiment(maison.getId());

        assertEquals(1, resp.niveauActuel());
        assertEquals(2, resp.niveauSuivant());
        assertEquals(2, resp.niveauChateauRequis());
    }

    @Test
    void ameliorationMaisonEtMine_augmentePointsDeVieMax() {
        royaume.crediterRessources(Ressource.BOIS, 1000);
        royaume.crediterRessources(Ressource.PIERRE, 1000);
        royaume.crediterRessources(Ressource.OR, 1000);
        royaume.crediterRessources(Ressource.NOURRITURE, 1000);
        royaume.setNiveau(2);
        royaume.getChateau().ameliorer();
        royaumeDAO.saveAndFlush(royaume);

        Maison maison = batimentService.creerMaison(royaume.getId(), null, "Maison", 2);
        maison.getChantier().finaliser(maison.getChantier().getDateFinPrevue().plusSeconds(1));
        batimentDAO.saveAndFlush(maison);

        batimentService.ameliorerBatiment(maison.getId(), 2);
        maison.getChantier().finaliser(maison.getChantier().getDateFinPrevue().plusSeconds(1));
        batimentDAO.saveAndFlush(maison);

        assertEquals(2, maison.getNiveau());
        assertEquals(400, maison.getPointsDeVieMax());
        assertEquals(400, maison.getPointsDeVie());

        BatimentProduction mine = batimentService.creerBatimentProduction(
            royaume.getId(), null, "Mine", 500, Ressource.OR, 10, 5
        );
        mine.getChantier().finaliser(mine.getChantier().getDateFinPrevue().plusSeconds(1));
        batimentDAO.saveAndFlush(mine);

        batimentService.ameliorerBatiment(mine.getId(), 2);
        mine.getChantier().finaliser(mine.getChantier().getDateFinPrevue().plusSeconds(1));
        batimentDAO.saveAndFlush(mine);

        assertEquals(2, mine.getNiveau());
        assertEquals(1000, mine.getPointsDeVieMax());
        assertTrue(mine.getPointsDeVie() == 1000);
    }

    @Test
    void ameliorerBatiment_refuse409PourChateauDirectement() {
        Integer chateauId = royaume.getChateau().getId();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
            batimentService.ameliorerBatiment(chateauId, 1)
        );

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }
}

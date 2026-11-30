package royaume.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import royaume.dao.IDAOAttaque;
import royaume.dao.IDAOPartie;
import royaume.dao.IDAORoyaume;
import royaume.dto.response.TickerResponse;
import royaume.model.Partie;
import royaume.model.Royaume;
import royaume.model.StatutPartie;
import royaume.model.militaire.Attaque;
import royaume.model.militaire.ContingentTroupe;
import royaume.model.militaire.StatutAttaque;
import royaume.model.militaire.TypeTroupe;
import royaume.model.peuple.Population;
import royaume.model.peuple.Teuteus;

@ExtendWith(MockitoExtension.class)
class TickerServiceTest {

    @Mock
    private IDAOPartie daoPartie;
    @Mock
    private IDAORoyaume daoRoyaume;
    @Mock
    private IDAOAttaque daoAttaque;

    @InjectMocks
    private TickerService tickerService;

    @Test
    void executerTick_devraitAvancerHorlogeEtSauvegarder() {
        Partie partie = new Partie("Partie 1", 2.0, 4);
        partie.setId(1);
        partie.setStatut(StatutPartie.EN_COURS);

        when(daoPartie.findById(1)).thenReturn(Optional.of(partie));
        when(daoPartie.save(partie)).thenReturn(partie);

        TickerResponse first = tickerService.executerTick(1, 60);
        LocalDateTime t1 = first.tempsCourant();

        TickerResponse second = tickerService.executerTick(1, 120);
        LocalDateTime t2 = second.tempsCourant();

        assertNotNull(t1);
        assertEquals(2.0, first.vitesseSimulation());
        assertTrue(t2.isAfter(t1));
        assertEquals(t1.plusSeconds(120), t2);
        verify(daoPartie, times(2)).save(partie);
    }

    @Test
    void executerTick_devraitLever404_quandPartieAbsente() {
        when(daoPartie.findById(99)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> tickerService.executerTick(99, 60));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(daoPartie, never()).save(any());
    }

    @Test
    void executerTick_devraitLever409_quandPartieNonEnCours() {
        Partie partie = new Partie("Partie Attente", 1.0, 4);
        partie.setId(2);
        partie.setStatut(StatutPartie.EN_ATTENTE);
        when(daoPartie.findById(2)).thenReturn(Optional.of(partie));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> tickerService.executerTick(2, 60));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(daoPartie, never()).save(any());
    }

    @Test
    void getTempsCourant_devraitLever409_quandAucunTickExecute() {
        Partie partie = new Partie("Partie 1", 1.0, 4);
        partie.setId(3);
        partie.setStatut(StatutPartie.EN_COURS);
        when(daoPartie.findById(3)).thenReturn(Optional.of(partie));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> tickerService.getTempsCourant(3));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void getTempsCourant_devraitRetournerHorlogeApresPremierTick() {
        Partie partie = new Partie("Partie 1", 1.0, 4);
        partie.setId(4);
        partie.setStatut(StatutPartie.EN_COURS);
        when(daoPartie.findById(4)).thenReturn(Optional.of(partie));
        when(daoPartie.save(partie)).thenReturn(partie);

        TickerResponse tick = tickerService.executerTick(4, 60);
        TickerResponse current = tickerService.getTempsCourant(4);

        assertEquals(tick.tempsCourant(), current.tempsCourant());
    }

    @Test
    void tickAutomatique_devraitExecuterTickSurToutesPartiesEnCours() {
        Partie p1 = new Partie("P1", 1.0, 2);
        p1.setId(10);
        p1.setStatut(StatutPartie.EN_COURS);

        when(daoPartie.findByStatut(StatutPartie.EN_COURS)).thenReturn(List.of(p1));
        when(daoPartie.findById(10)).thenReturn(Optional.of(p1));
        when(daoPartie.save(p1)).thenReturn(p1);

        tickerService.tickAutomatique();

        verify(daoPartie).save(p1);
    }

    @Test
    void tickAutomatique_vitesseElevee_neResoutPasPrematurementAttaqueEnTempsReel() {
        Population peuple = new Teuteus(1, "Teuteus", "Chef", 1.0);
        Royaume rA = new Royaume(1, "Att", peuple);
        Royaume rB = new Royaume(2, "Def", peuple);

        Partie partie = new Partie("Rapide", 20.0, 4);
        partie.setId(20);
        partie.inscrireRoyaume(rA);
        partie.inscrireRoyaume(rB);
        partie.setStatut(StatutPartie.EN_COURS);

        // Temps trajet ~15h à vitesse 1 -> ~45 min en vitesse 20 => encore en trajet après 1 tick (60s réelles)
        Attaque attaque = new Attaque(
            rA,
            rB,
            List.of(new ContingentTroupe(TypeTroupe.CAVALIER, 5)),
            LocalDateTime.now().minusMinutes(5),
            150.0,
            20.0
        );

        when(daoPartie.findByStatut(StatutPartie.EN_COURS)).thenReturn(List.of(partie));
        when(daoPartie.findById(20)).thenReturn(Optional.of(partie));
        when(daoAttaque.findByStatutIn(List.of(StatutAttaque.ALLER, StatutAttaque.RETOUR)))
            .thenReturn(List.of(attaque));
        when(daoPartie.save(partie)).thenReturn(partie);

        tickerService.tickAutomatique();

        assertEquals(StatutAttaque.ALLER, attaque.getStatut());
    }

    @Test
    void tickAutomatique_devraitAvancerHorlogeDe10SecondesFoisVitesseJeu() {
        Partie partie = new Partie("Vitesse 2", 2.0, 4);
        partie.setId(30);
        partie.setStatut(StatutPartie.EN_COURS);

        when(daoPartie.findByStatut(StatutPartie.EN_COURS)).thenReturn(List.of(partie));
        when(daoPartie.findById(30)).thenReturn(Optional.of(partie));
        when(daoPartie.save(partie)).thenReturn(partie);

        tickerService.tickAutomatique();
        LocalDateTime t1 = tickerService.getTempsCourant(30).tempsCourant();

        tickerService.tickAutomatique();
        LocalDateTime t2 = tickerService.getTempsCourant(30).tempsCourant();

        assertEquals(t1.plusSeconds(20), t2);
    }
}

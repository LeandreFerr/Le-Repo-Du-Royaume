package royaume.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import royaume.dao.IDAOAttaque;
import royaume.dao.IDAOPartie;
import royaume.dao.IDAORoyaume;
import royaume.dto.response.TickerResponse;
import royaume.model.Partie;
import royaume.model.Royaume;
import royaume.model.StatutPartie;
import royaume.model.militaire.Attaque;
import royaume.model.militaire.StatutAttaque;
import royaume.model.ticker.HorlogeJeu;
import royaume.model.ticker.MoteurJeu;

@Service 
public class TickerService {

    private static final Logger LOGGER = LoggerFactory.getLogger(TickerService.class);

    private final IDAOPartie daoPartie;
    private final IDAORoyaume daoRoyaume;
    private final IDAOAttaque daoAttaque;

    @Autowired
    private ObjectProvider<TickerService> selfProvider;

    @Value("${royaume.ticker.interval-ms:10000}")
    private long intervalMs = 10000L;

    private final Map<Integer, MoteurJeu> moteurs = new ConcurrentHashMap<>();

    public TickerService(IDAOPartie daoPartie, IDAORoyaume daoRoyaume, IDAOAttaque daoAttaque) {
        this.daoPartie = daoPartie;
        this.daoRoyaume = daoRoyaume;
        this.daoAttaque = daoAttaque;
    }

    public TickerResponse executerTick(Integer partieId, long secondes) {
        List<Integer> royaumeIds = daoPartie.findRoyaumeIdsByPartieId(partieId);
        TickerService proxy = (selfProvider != null) ? selfProvider.getObject() : this;
        return proxy.executerTickDansTransaction(partieId, secondes, null, royaumeIds);
    }

    public TickerResponse executerTickTempsReel(Integer partieId, long secondes) {
        List<Integer> royaumeIds = daoPartie.findRoyaumeIdsByPartieId(partieId);
        TickerService proxy = (selfProvider != null) ? selfProvider.getObject() : this;
        return proxy.executerTickDansTransaction(partieId, secondes, LocalDateTime.now(), royaumeIds);
    }

    @Transactional
    public TickerResponse executerTickDansTransaction(
            Integer partieId,
            long secondes,
            LocalDateTime tempsReferenceEvenements,
            List<Integer> royaumeIdsPrecharges) {

        List<Integer> idsVerrouilles = List.of();
        if (royaumeIdsPrecharges != null && !royaumeIdsPrecharges.isEmpty()) {
            idsVerrouilles = royaumeIdsPrecharges.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
            idsVerrouilles.forEach(daoRoyaume::findByIdForUpdate);
        }

        Partie partie = daoPartie.findById(partieId)
             .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La partie id=" + partieId + " n'existe pas."));

        if (partie.getStatut() != StatutPartie.EN_COURS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La partie id=" + partieId + " n'est pas EN_COURS");
        }

        List<Attaque> attaquesPartie = new ArrayList<>();
        if (!partie.getRoyaumes().isEmpty()) {
            if (idsVerrouilles.isEmpty()) {
                partie.getRoyaumes().stream()
                    .map(Royaume::getId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .sorted()
                    .forEach(daoRoyaume::findByIdForUpdate);
            }

            Set<Integer> royaumeIds = partie.getRoyaumes().stream()
                .map(Royaume::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

            if (!royaumeIds.isEmpty()) {
                attaquesPartie = daoAttaque.findByStatutIn(List.of(StatutAttaque.ALLER, StatutAttaque.RETOUR))
                    .stream()
                    .filter(a -> a.getAttaquant() != null && royaumeIds.contains(a.getAttaquant().getId()))
                    .collect(Collectors.toCollection(ArrayList::new));
            }
        }

        MoteurJeu moteur = moteurs.computeIfAbsent(partieId, id -> new MoteurJeu(partie, new HorlogeJeu(LocalDateTime.now(), partie.getVitesseJeu())));
        moteur.setPartie(partie);
        moteur.setAttaques(attaquesPartie);
        moteur.executerTick(Duration.ofSeconds(secondes), tempsReferenceEvenements);
        if (!attaquesPartie.isEmpty()) {
            daoAttaque.saveAll(attaquesPartie);
        }
        daoPartie.save(partie);
        return new TickerResponse(partieId, moteur.getHorloge().getTempsCourant(), moteur.getHorloge().getVitesseSimulation());
    }

    @Scheduled(fixedDelayString = "${royaume.ticker.interval-ms:10000}")
    public void tickAutomatique() {
        List<Partie> partiesEnCours = daoPartie.findByStatut(StatutPartie.EN_COURS);
        TickerService proxy = (selfProvider != null) ? selfProvider.getObject() : this;
        double intervalSecondes = Math.max(1.0, intervalMs / 1000.0);
        for (Partie partie : partiesEnCours) {
            try {
                long secondesSimulees = Math.max(1L, Math.round(intervalSecondes * partie.getVitesseJeu()));
                proxy.executerTickTempsReel(partie.getId(), secondesSimulees);
            } catch (Exception ex) {
                LOGGER.warn("Echec du tick automatique pour la partie id={}: {}", partie.getId(), ex.getMessage());
            }
        }
    }

    @Transactional(readOnly = true)
    public TickerResponse getTempsCourant(Integer partieId) {
        Partie partie = daoPartie.findById(partieId)
             .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La partie id=" + partieId + " n'existe pas."));
        MoteurJeu moteur = moteurs.get(partieId);
        if (partie.getStatut() != StatutPartie.EN_COURS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La partie id=" + partieId + " n'est pas EN_COURS");
        }
        if (moteur == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Le moteur de jeu n'a pas encore exécuté son premier tick.");
        }
        return new TickerResponse(partieId, moteur.getHorloge().getTempsCourant(), moteur.getHorloge().getVitesseSimulation());
    }
}

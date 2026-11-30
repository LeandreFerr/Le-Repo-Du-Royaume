package royaume.service;

import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
    name = "royaume.scheduling.enabled",
    havingValue = "true",
    matchIfMissing = true
)
public class AttaqueScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(AttaqueScheduler.class);

    private final AttaqueService attaqueService;

    public AttaqueScheduler(AttaqueService attaqueService) {
        this.attaqueService = attaqueService;
    }

    @Scheduled(fixedDelay = 2000)
    public void traiterAttaquesEchues() {
        LocalDateTime maintenant = LocalDateTime.now();
        List<Integer> ids = attaqueService.listerIdsAttaquesEchues(maintenant);

        for (Integer id : ids) {
            try {
                attaqueService.traiterAttaqueSiEchue(id, maintenant);
            } catch (Exception ex) {
                LOGGER.warn("Echec du traitement automatique de l'attaque id={}: {}", id, ex.getMessage());
            }
        }
    }
}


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
public class ChantierScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ChantierScheduler.class);

    private final ChantierService chantierService;

    public ChantierScheduler(ChantierService chantierService) {
        this.chantierService = chantierService;
    }

    @Scheduled(fixedDelay = 1000)
    public void finaliserChantiersTermines() {

        LocalDateTime maintenant = LocalDateTime.now();
        List<Integer> ids = chantierService.listerIdsChantiersEchus(maintenant);

        for (Integer id : ids) {
            try {
                chantierService.finaliserChantierSiPret(id, maintenant);
            } catch (Exception ex) {
                LOGGER.warn("Echec de finalisation du chantier id={}: {}", id, ex.getMessage());
            }
        }
    }
}

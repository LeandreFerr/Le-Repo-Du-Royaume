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
public class FormationScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(FormationScheduler.class);

    private final SessionEntrainementService sessionEntrainementService;

    public FormationScheduler(SessionEntrainementService sessionEntrainementService) {
        this.sessionEntrainementService = sessionEntrainementService;
    }

    @Scheduled(fixedDelay = 5000)
    public void finaliserFormationsEchues() {
        LocalDateTime maintenant = LocalDateTime.now();
        List<Integer> royaumeIds = sessionEntrainementService.listerRoyaumeIdsFormationsEchues(maintenant);

        for (Integer royaumeId : royaumeIds) {
            try {
                sessionEntrainementService.traiterFormationsRoyaume(royaumeId, maintenant);
            } catch (Exception ex) {
                LOGGER.warn("Echec de finalisation des formations pour royaume id={}: {}", royaumeId, ex.getMessage());
            }
        }
    }
}

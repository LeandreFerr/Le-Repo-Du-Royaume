package royaume.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import royaume.dao.IDAORoyaume;
import royaume.dao.IDAOSessionEntrainement;
import royaume.dto.request.EntrainerTroupeRequest;
import royaume.dto.response.ContingentTroupeResponse;
import royaume.dto.response.SessionEntrainementResponse;
import royaume.model.Royaume;
import royaume.model.militaire.ContingentTroupe;
import royaume.model.militaire.SessionEntrainement;

@Service
@Transactional(readOnly = true)
public class SessionEntrainementService {

    private final IDAOSessionEntrainement daoSession;
    private final IDAORoyaume daoRoyaume;

    public SessionEntrainementService(IDAOSessionEntrainement daoSession, IDAORoyaume daoRoyaume) {
        this.daoSession = daoSession;
        this.daoRoyaume = daoRoyaume;
    }

    @Transactional
    public SessionEntrainementResponse entrainer(EntrainerTroupeRequest request) {

        Royaume royaume = trouverRoyaumePourEcriture(request.royaumeId());

        boolean accepte = royaume.entrainerTroupe(request.type(), request.quantite(), LocalDateTime.now());

        if (!accepte) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Entraînement impossible : royaume en ruine, population ou ressources insuffisantes.");
        }

        // flush : la cascade persiste la session et lui attribue son id
        daoRoyaume.saveAndFlush(royaume);

        List<SessionEntrainement> sessions = royaume.getSessions();
        return convertirEnResponse(sessions.get(sessions.size() - 1));
    }

    @Transactional
    public List<SessionEntrainementResponse> sessions(Integer royaumeId, boolean finalisee) {

        LocalDateTime maintenant = LocalDateTime.now();
        Royaume royaume = finaliserSiEchues(royaumeId, maintenant);

        return daoSession.findByRoyaumeAndFinalisee(royaume, finalisee).stream()
                .map(this::convertirEnResponse)
                .toList();
    }

    @Transactional
    public List<ContingentTroupeResponse> garnison(Integer royaumeId) {

        LocalDateTime maintenant = LocalDateTime.now();
        Royaume royaume = finaliserSiEchues(royaumeId, maintenant);

        return royaume.getGarnison().stream()
                .map(this::convertirContingentEnResponse)
                .toList();
    }

    public List<Integer> listerRoyaumeIdsFormationsEchues(LocalDateTime maintenant) {
        return daoSession.findRoyaumeIdsAvecSessionsEchues(maintenant);
    }

    @Transactional
    public void traiterFormationsRoyaume(Integer royaumeId, LocalDateTime maintenant) {
        if (!daoSession.existsByRoyaumeIdAndFinaliseeFalseAndDateFinPrevueLessThanEqual(royaumeId, maintenant)) {
            return;
        }
        Royaume royaume = daoRoyaume.findByIdForUpdate(royaumeId).orElse(null);
        if (royaume == null) {
            return;
        }
        royaume.traiterFormations(maintenant);
        daoRoyaume.saveAndFlush(royaume);
    }

    private Royaume finaliserSiEchues(Integer royaumeId, LocalDateTime maintenant) {
        if (daoSession.existsByRoyaumeIdAndFinaliseeFalseAndDateFinPrevueLessThanEqual(royaumeId, maintenant)) {
            Royaume royaume = trouverRoyaumePourEcriture(royaumeId);
            royaume.traiterFormations(maintenant);
            return daoRoyaume.saveAndFlush(royaume);
        }
        return trouverRoyaume(royaumeId);
    }

    private Royaume trouverRoyaume(Integer id) {
        return daoRoyaume.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Le royaume " + id + " n'existe pas."));
    }

    private Royaume trouverRoyaumePourEcriture(Integer id) {
        return daoRoyaume.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Le royaume " + id + " n'existe pas."));
    }

    private SessionEntrainementResponse convertirEnResponse(SessionEntrainement s) {
        return new SessionEntrainementResponse(
                s.getId(),
                s.getTypeTroupe(),
                s.getQuantite(),
                s.getDateDebut(),
                s.getDateFinPrevue(),
                s.isFinalisee(),
                s.getRoyaume().getId()
        );
    }

    private ContingentTroupeResponse convertirContingentEnResponse(ContingentTroupe c) {
        return new ContingentTroupeResponse(c.getType(), c.getQuantite());
    }
}
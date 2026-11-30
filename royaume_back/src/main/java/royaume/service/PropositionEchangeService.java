
package royaume.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import royaume.dao.IDAOPartie;
import royaume.dao.IDAOPropositionEchange;
import royaume.dao.IDAORoyaume;
import royaume.dto.QuantiteRessourceDTO;
import royaume.dto.response.PropositionEchangeResponse;
import royaume.model.Partie;
import royaume.model.PropositionEchange;
import royaume.model.QuantiteRessource;
import royaume.model.Royaume;
import royaume.model.StatutEchange;

@Service
public class PropositionEchangeService {


    private static final Integer ID_ROYAUME_ADVERSE = 2;

    private final IDAORoyaume royaumeDAO;
    private final IDAOPropositionEchange propositionEchangeDAO;
    private final IDAOPartie partieDAO;

    @Autowired
    private ObjectProvider<PropositionEchangeService> selfProvider;

    public PropositionEchangeService(
            IDAORoyaume royaumeDAO,
            IDAOPropositionEchange propositionEchangeDAO,
            IDAOPartie partieDAO) {

        this.royaumeDAO = royaumeDAO;
        this.propositionEchangeDAO = propositionEchangeDAO;
        this.partieDAO = partieDAO;
    }

    private Royaume recupererRoyaume(Integer id) {
        return royaumeDAO.findById(id)
            .orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Royaume introuvable : " + id)
            );
    }

    private Royaume recupererRoyaumePourEcriture(Integer id) {
        return royaumeDAO.findByIdForUpdate(id)
            .orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Royaume introuvable : " + id)
            );
    }

    private void verrouillerRoyaumesOrdonnes(Integer id1, Integer id2) {
        if (id1.equals(id2)) {
            recupererRoyaumePourEcriture(id1);
            return;
        }
        if (id1 < id2) {
            recupererRoyaumePourEcriture(id1);
            recupererRoyaumePourEcriture(id2);
        } else {
            recupererRoyaumePourEcriture(id2);
            recupererRoyaumePourEcriture(id1);
        }
    }

    private void verifierMemePartie(Royaume r1, Royaume r2) {
        Optional<Partie> p1 = partieDAO.findFirstByRoyaumeId(r1.getId());
        Optional<Partie> p2 = partieDAO.findFirstByRoyaumeId(r2.getId());
        if (p1.isPresent() || p2.isPresent()) {
            if (p1.isEmpty() || p2.isEmpty() || !p1.get().getId().equals(p2.get().getId())) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Les deux royaumes doivent appartenir à la même partie."
                );
            }
        }
    }

    // =========================================
    // CREER UNE PROPOSITION
    // =========================================
    @Transactional
    public PropositionEchange creerProposition(
            Integer expediteurId,
            QuantiteRessource offerte,
            QuantiteRessource demandee) {
        return creerProposition(expediteurId, ID_ROYAUME_ADVERSE, offerte, demandee);
    }

    @Transactional
    public PropositionEchange creerProposition(
            Integer expediteurId,
            Integer destinataireId,
            QuantiteRessource offerte,
            QuantiteRessource demandee) {

        Integer cibleId = destinataireId != null ? destinataireId : ID_ROYAUME_ADVERSE;
        Royaume expediteur = recupererRoyaume(expediteurId);
        Royaume destinataire = recupererRoyaume(cibleId);

        if (expediteur.getId().equals(destinataire.getId())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Un royaume ne peut pas proposer un échange à lui-même."
            );
        }

        if (expediteur.isEnRuine() || destinataire.isEnRuine()) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Un royaume en ruine ne peut pas effectuer d'échange."
            );
        }

        verifierMemePartie(expediteur, destinataire);

        verifierQuantite(offerte, "offerte");
        verifierQuantite(demandee, "demandée");

        if (!expediteur.aAssezDeRessources(
                offerte.getRessource(),
                offerte.getQuantite())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Tu ne possèdes pas suffisamment de ressources pour cette proposition."
            );
        }

        PropositionEchange echange = new PropositionEchange(
            null,
            LocalDateTime.now(),
            StatutEchange.EN_ATTENTE,
            expediteur,
            destinataire,
            offerte,
            demandee
        );

        return propositionEchangeDAO.save(echange);
    }
    private void verifierQuantite(
            QuantiteRessource quantite,
            String nom) {

        if (quantite == null
                || quantite.getRessource() == null
                || quantite.getQuantite() <= 0) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "La quantité " + nom + " est invalide."
            );
        }
    }

    @Transactional(readOnly = true)
    public Integer trouverDestinataireIdParProposition(Integer id) {
        PropositionEchange proposition = propositionEchangeDAO.findById(id)
            .orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Proposition introuvable : " + id)
            );
        return proposition.getDestinataire().getId();
    }

    // =========================================
    // RECUPERER LES PROPOSITIONS
    // =========================================

    @Transactional(readOnly = true)
    public List<PropositionEchangeResponse> recupererPropositions() {

        return propositionEchangeDAO.findAll()
            .stream()
            .map(this::convertirEnResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<PropositionEchangeResponse>
            recupererPropositionsDestinataire(Integer destinataireId) {

        return propositionEchangeDAO
            .findByDestinataireId(destinataireId)
            .stream()
            .map(this::convertirEnResponse)
            .toList();
    }

    public PropositionEchangeResponse convertirEnResponse(
            PropositionEchange echange) {

        return new PropositionEchangeResponse(
            echange.getId(),
            echange.getDateCreation(),
            echange.getStatut(),
            echange.getExpediteur().getId(),
            echange.getExpediteur().getNom(),
            echange.getDestinataire().getId(),
            echange.getDestinataire().getNom(),
            convertirQuantite(echange.getOfferte()),
            convertirQuantite(echange.getDemandee())
        );
    }

    private QuantiteRessourceDTO convertirQuantite(
            QuantiteRessource quantite) {

        if (quantite == null) {
            return null;
        }

        return new QuantiteRessourceDTO(
            quantite.getRessource(),
            quantite.getQuantite()
        );
    }
// =========================================
// ACCEPTER UNE PROPOSITION
// =========================================

public PropositionEchange accepterProposition(Integer id) {

    Integer expediteurId = propositionEchangeDAO.findExpediteurIdById(id)
        .orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Proposition introuvable : " + id)
        );
    Integer destinataireId = propositionEchangeDAO.findDestinataireIdById(id)
        .orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Proposition introuvable : " + id)
        );

    PropositionEchangeService proxy = (selfProvider != null) ? selfProvider.getObject() : this;
    return proxy.accepterPropositionDansTransaction(id, expediteurId, destinataireId);
}

@Transactional
public PropositionEchange accepterPropositionDansTransaction(Integer id, Integer expediteurId, Integer destinataireId) {

    verrouillerRoyaumesOrdonnes(expediteurId, destinataireId);

    PropositionEchange proposition = propositionEchangeDAO.findByIdForUpdate(id)
        .orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Proposition introuvable : " + id)
        );

    if (proposition.getStatut() != StatutEchange.EN_ATTENTE) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Cette proposition n'est plus en attente."
        );
    }

    verifierMemePartie(proposition.getExpediteur(), proposition.getDestinataire());

    proposition.accepter();

    if (proposition.getStatut() != StatutEchange.ACCEPTE) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Impossible d'effectuer cet échange. Vérifiez les ressources disponibles."
        );
    }

    royaumeDAO.save(proposition.getExpediteur());
    royaumeDAO.save(proposition.getDestinataire());
    return propositionEchangeDAO.save(proposition);
}


// =========================================
// REFUSER UNE PROPOSITION
// =========================================

@Transactional
public PropositionEchange refuserProposition(Integer id) {

    PropositionEchange proposition = propositionEchangeDAO.findByIdForUpdate(id)
        .orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Proposition introuvable : " + id)
        );

    if (proposition.getStatut() != StatutEchange.EN_ATTENTE) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Cette proposition n'est plus en attente."
        );
    }

    proposition.refuser();

    return propositionEchangeDAO.save(proposition);
}

}


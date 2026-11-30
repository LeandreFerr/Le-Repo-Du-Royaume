
package royaume.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import royaume.dao.IDAOChantierConstruction;
import royaume.dao.IDAORoyaume;
import royaume.dto.response.ChantierConstructionResponse;
import royaume.model.batiment.ChantierConstruction;

@Service
public class ChantierService {

    private final IDAOChantierConstruction chantierDAO;
    private final IDAORoyaume royaumeDAO;

    @Autowired
    private ObjectProvider<ChantierService> selfProvider;

    public ChantierService(
            IDAOChantierConstruction chantierDAO,
            IDAORoyaume royaumeDAO) {
        this.chantierDAO = chantierDAO;
        this.royaumeDAO = royaumeDAO;
    }

    // =========================================
    // RECUPERATION PAR ID
    // =========================================

    @Transactional(readOnly = true)
    public ChantierConstructionResponse trouverParId(Integer id) {

        ChantierConstruction chantier = chantierDAO.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Chantier introuvable : " + id
            ));

        return convertirEnResponse(chantier);
    }

    // =========================================
    // RECUPERATION PAR BATIMENT
    // =========================================

    @Transactional(readOnly = true)
    public ChantierConstructionResponse trouverParBatimentId(
            Integer batimentId) {

        ChantierConstruction chantier =
            chantierDAO.findByBatiment_Id(batimentId)
                .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Aucun chantier actif pour ce bâtiment."
                ));

        return convertirEnResponse(chantier);
    }

    // =========================================
    // RECUPERATION DE TOUS LES CHANTIERS
    // =========================================

    @Transactional(readOnly = true)
    public List<ChantierConstructionResponse> trouverTous() {

        return chantierDAO.findAll()
            .stream()
            .map(this::convertirEnResponse)
            .toList();
    }

    // =========================================
    // AJOUTER DES OUVRIERS
    // =========================================

    public ChantierConstructionResponse ajouterOuvriers(
            Integer id,
            int nombre) {

        Integer royaumeId = chantierDAO.findRoyaumeIdById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Chantier introuvable : " + id
            ));

        ChantierService proxy = (selfProvider != null) ? selfProvider.getObject() : this;
        return proxy.ajouterOuvriersDansTransaction(royaumeId, id, nombre);
    }

    @Transactional
    public ChantierConstructionResponse ajouterOuvriersDansTransaction(
            Integer royaumeId,
            Integer id,
            int nombre) {

        ChantierConstruction chantier = recupererAvecVerrou(royaumeId, id);

        try {
            chantier.assignerOuvriers(nombre);
            royaumeDAO.save(chantier.getRoyaume());
            return convertirEnResponse(chantierDAO.save(chantier));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage());
        }
    }

    // =========================================
    // RETIRER DES OUVRIERS
    // =========================================

    public ChantierConstructionResponse retirerOuvriers(
            Integer id,
            int nombre) {

        Integer royaumeId = chantierDAO.findRoyaumeIdById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Chantier introuvable : " + id
            ));

        ChantierService proxy = (selfProvider != null) ? selfProvider.getObject() : this;
        return proxy.retirerOuvriersDansTransaction(royaumeId, id, nombre);
    }

    @Transactional
    public ChantierConstructionResponse retirerOuvriersDansTransaction(
            Integer royaumeId,
            Integer id,
            int nombre) {

        ChantierConstruction chantier = recupererAvecVerrou(royaumeId, id);

        try {
            chantier.retirerOuvriers(nombre);
            royaumeDAO.save(chantier.getRoyaume());
            return convertirEnResponse(chantierDAO.save(chantier));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public Integer trouverRoyaumeIdParChantier(Integer id) {
        return chantierDAO.findRoyaumeIdById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Chantier introuvable : " + id
            ));
    }

    @Transactional(readOnly = true)
    public List<Integer> listerIdsChantiersEchus(LocalDateTime maintenant) {
        return chantierDAO.findByDateFinPrevueLessThanEqual(maintenant)
            .stream()
            .filter(c -> c.estPretAAchever(maintenant))
            .map(ChantierConstruction::getId)
            .toList();
    }

    public boolean finaliserChantierSiPret(Integer chantierId, LocalDateTime maintenant) {
        Integer royaumeId = chantierDAO.findRoyaumeIdById(chantierId).orElse(null);
        if (royaumeId == null) {
            return false;
        }
        ChantierService proxy = (selfProvider != null) ? selfProvider.getObject() : this;
        return proxy.finaliserChantierSiPretDansTransaction(royaumeId, chantierId, maintenant);
    }

    @Transactional
    public boolean finaliserChantierSiPretDansTransaction(
            Integer royaumeId,
            Integer chantierId,
            LocalDateTime maintenant) {
        royaumeDAO.findByIdForUpdate(royaumeId);

        ChantierConstruction chantier = chantierDAO.findByIdForUpdate(chantierId).orElse(null);
        if (chantier == null || !chantier.estPretAAchever(maintenant)) {
            return false;
        }

        chantier.finaliser(maintenant);
        royaumeDAO.save(chantier.getRoyaume());
        return true;
    }

    // =========================================
    // RECUPERATION INTERNE
    // =========================================

    private ChantierConstruction recupererAvecVerrou(Integer royaumeId, Integer id) {
        royaumeDAO.findByIdForUpdate(royaumeId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Royaume introuvable : " + royaumeId
            ));
        return chantierDAO.findByIdForUpdate(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Chantier introuvable : " + id
            ));
    }

    // =========================================
    // CONVERSION DTO
    // =========================================

    private ChantierConstructionResponse convertirEnResponse(
            ChantierConstruction chantier) {

        return new ChantierConstructionResponse(
            chantier.getId(),
            chantier.getBatiment().getId(),
            chantier.getRoyaume().getId(),
            chantier.getDateDebut(),
            chantier.getDateFinPrevue(),
            chantier.getOuvriersMinimum(),
            chantier.getOuvriersAssignes(),
            chantier.getTempsBaseSecondes(),
            chantier.isAmelioration()
        );
    }

    // =========================================
// RECUPERATION PAR ROYAUME
// =========================================

@Transactional(readOnly = true)
public List<ChantierConstructionResponse> trouverParRoyaumeId(
        Integer royaumeId) {

    return chantierDAO.findByRoyaume_Id(royaumeId)
        .stream()
        .map(this::convertirEnResponse)
        .toList();
}
}


package royaume.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import royaume.dao.IDAOChantierConstruction;
import royaume.dao.IDAORoyaume;
import royaume.dto.response.ChantierConstructionResponse;
import royaume.model.batiment.ChantierConstruction;

@Service
@Transactional
public class ChantierService {

    private final IDAOChantierConstruction chantierDAO;
    private final IDAORoyaume royaumeDAO;

    public ChantierService(
            IDAOChantierConstruction chantierDAO,
            IDAORoyaume royaumeDAO) {
        this.chantierDAO = chantierDAO;
        this.royaumeDAO = royaumeDAO;
    }

    // =========================================
    // RECUPERATION PAR ID
    // =========================================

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

        ChantierConstruction chantier = recupererAvecVerrou(id);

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

        ChantierConstruction chantier = recupererAvecVerrou(id);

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
        return recuperer(id).getRoyaume().getId();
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
        ChantierConstruction chantierInfo = chantierDAO.findById(chantierId).orElse(null);
        if (chantierInfo == null) {
            return false;
        }
        royaumeDAO.findByIdForUpdate(chantierInfo.getRoyaume().getId());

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

    private ChantierConstruction recuperer(Integer id) {

        return chantierDAO.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Chantier introuvable : " + id
            ));
    }

    private ChantierConstruction recupererAvecVerrou(Integer id) {
        Integer royaumeId = recuperer(id).getRoyaume().getId();
        royaumeDAO.findByIdForUpdate(royaumeId);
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

public List<ChantierConstructionResponse> trouverParRoyaumeId(
        Integer royaumeId) {

    return chantierDAO.findByRoyaume_Id(royaumeId)
        .stream()
        .map(this::convertirEnResponse)
        .toList();
}
}

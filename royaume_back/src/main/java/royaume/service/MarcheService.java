package royaume.service;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import royaume.dao.IDAOMarche;
import royaume.dao.IDAOOffreMarche;
import royaume.dao.IDAOPartie;
import royaume.dao.IDAORoyaume;
import royaume.dto.QuantiteRessourceDTO;
import royaume.dto.response.OffreMarcheResponse;
import royaume.model.Marche;
import royaume.model.OffreMarche;
import royaume.model.Partie;
import royaume.model.QuantiteRessource;
import royaume.model.Royaume;
import royaume.model.StatutOffre;

@Service
public class MarcheService {
	
	private final IDAOOffreMarche offreMarcheDAO;
	private final IDAORoyaume royaumeDAO;
	private final IDAOMarche marcheDAO;
	private final IDAOPartie partieDAO;

	@Autowired
	private ObjectProvider<MarcheService> selfProvider;
	
	public MarcheService(
			IDAOOffreMarche offreMarcheDAO,
			IDAORoyaume royaumeDAO,
			IDAOMarche marcheDAO,
			IDAOPartie partieDAO) {
		this.royaumeDAO = royaumeDAO;
		this.offreMarcheDAO = offreMarcheDAO;
		this.marcheDAO = marcheDAO;
		this.partieDAO = partieDAO;
	}
	
	 // =========================================
    // RECUPERATION DU ROYAUME ET DU MARCHE PAR ID
    // =========================================

    private Royaume recupererRoyaumePourEcriture(Integer id) {
        return royaumeDAO.findByIdForUpdate(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Royaume introuvable : " + id
            ));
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
    
    private Marche recupererOuCreerMarche() {
        return marcheDAO.findAll().stream()
            .findFirst()
            .orElseGet(() -> marcheDAO.save(new Marche(null, "Marche")));
    }
    
    // =========================================
    // OFFRE MARCHE
    // =========================================
    
    @Transactional
    public OffreMarche publierOffre(Integer royaumeIdVendeur, QuantiteRessource aVendre, QuantiteRessource aRecevoir) {
        Royaume vendeur = recupererRoyaumePourEcriture(royaumeIdVendeur);
        Marche marche = recupererOuCreerMarche();
        
        try {
            OffreMarche offre = marche.publierOffre(vendeur, aVendre, aRecevoir);
            royaumeDAO.save(vendeur);
            return offreMarcheDAO.save(offre);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage());
        }
    }


    @Transactional(readOnly = true)
    public List<OffreMarcheResponse> recupererOffresResponse() {
        return recupererOffresResponse(null, null);
    }

    @Transactional(readOnly = true)
    public List<OffreMarcheResponse> recupererOffresResponse(Integer partieId, Integer royaumeId) {
        List<OffreMarche> offres;
        if (partieId != null) {
            offres = offreMarcheDAO.findByPartieId(partieId);
        } else if (royaumeId != null) {
            offres = offreMarcheDAO.findByRoyaumePartie(royaumeId);
        } else {
            offres = offreMarcheDAO.findAll();
        }

        return offres
            .stream()
            .map(offre -> new OffreMarcheResponse(
                offre.getId(),
                offre.getDatePublication(),
                offre.getStatut(),
                offre.getVendeur().getId(),
                offre.getVendeur().getNom(),
                convertirQuantite(offre.getPropose()),
                convertirQuantite(offre.getDemande())
            ))
            .toList();
    }
    private QuantiteRessourceDTO convertirQuantite(QuantiteRessource q) {
	    if (q == null) return null;
	    return new QuantiteRessourceDTO(q.getRessource(), q.getQuantite());
	}

  @Transactional(readOnly = true)
  public OffreMarche recupererOffre(Integer id) {
    return offreMarcheDAO.findById(id)
        .orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Offre introuvable : " + id)
        );
  }

  @Transactional(readOnly = true)
  public Integer trouverVendeurIdParOffre(Integer offreId) {
    OffreMarche offre = recupererOffre(offreId);
    if (offre.getVendeur() == null) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Vendeur introuvable.");
    }
    return offre.getVendeur().getId();
  }

    
public void annulerOffre(Integer id) {
    Integer vendeurId = offreMarcheDAO.findVendeurIdById(id)
        .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Offre ou vendeur introuvable : " + id
        ));

    MarcheService proxy = (selfProvider != null) ? selfProvider.getObject() : this;
    proxy.annulerOffreDansTransaction(id, vendeurId);
}

@Transactional
public void annulerOffreDansTransaction(Integer id, Integer vendeurId) {

    // 1. Verrouiller dans l'ordre Royaume -> Offre dès la première requête
    Royaume vendeur = recupererRoyaumePourEcriture(vendeurId);

    OffreMarche offre = offreMarcheDAO.findByIdForUpdate(id)
        .orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Offre introuvable : " + id)
        );

    // 2. Vérifier que l'offre est encore disponible
    if (offre.getStatut() != StatutOffre.DISPONIBLE) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Impossible d'annuler cette offre : elle n'est plus disponible."
        );
    }

    // 3. Récupérer les ressources proposées
    QuantiteRessource ressourcesProposees = offre.getPropose();

    if (ressourcesProposees == null) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Les ressources proposées sont introuvables.");
    }

    // 4. Restituer les ressources au vendeur
    vendeur.crediterRessources(
        ressourcesProposees.getRessource(),
        ressourcesProposees.getQuantite()
    );

    // 5. Passer l'offre au statut ANNULEE
    offre.setStatut(StatutOffre.ANNULEE);

    // 6. Sauvegarder les modifications
    royaumeDAO.save(vendeur);
    offreMarcheDAO.save(offre);
}


    
public void accepterOffre(Integer id, Integer acheteurId) {
    Integer vendeurId = offreMarcheDAO.findVendeurIdById(id)
        .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Offre ou vendeur introuvable : " + id
        ));

    if (vendeurId.equals(acheteurId)) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Un royaume ne peut pas accepter sa propre offre."
        );
    }

    MarcheService proxy = (selfProvider != null) ? selfProvider.getObject() : this;
    proxy.accepterOffreDansTransaction(id, vendeurId, acheteurId);
}

@Transactional
public void accepterOffreDansTransaction(Integer id, Integer vendeurId, Integer acheteurId) {

    // 1. Verrouiller les royaumes par ID croissant dès le début, puis l'offre
    verrouillerRoyaumesOrdonnes(vendeurId, acheteurId);

    OffreMarche offre = offreMarcheDAO.findByIdForUpdate(id)
        .orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Offre introuvable : " + id)
        );

    // 2. Vérifier que l'offre est disponible
    if (offre.getStatut() != StatutOffre.DISPONIBLE) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Cette offre n'est plus disponible."
        );
    }

    Royaume vendeur = offre.getVendeur();
    Royaume acheteur = recupererRoyaumePourEcriture(acheteurId);

    if (vendeur.isEnRuine() || acheteur.isEnRuine()) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Un royaume en ruine ne peut pas commercer."
        );
    }

    verifierMemePartie(vendeur, acheteur);

    // 3. Récupérer les ressources demandées et proposées
    QuantiteRessource demande = offre.getDemande();
    QuantiteRessource propose = offre.getPropose();

    if (demande == null || propose == null) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Les ressources de l'offre sont invalides."
        );
    }

    // 4. Vérifier que l'acheteur possède suffisamment de ressources
    if (!acheteur.aAssezDeRessources(
            demande.getRessource(),
            demande.getQuantite())) {

        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "L'acheteur ne possède pas suffisamment de ressources."
        );
    }

    // 5. Débiter les ressources demandées chez l'acheteur
    boolean debitReussi = acheteur.debiterRessources(
        demande.getRessource(),
        demande.getQuantite()
    );

    if (!debitReussi) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Impossible de débiter les ressources de l'acheteur."
        );
    }

    // 6. Créditer les ressources demandées chez le vendeur et proposées chez l'acheteur
    vendeur.crediterRessources(
        demande.getRessource(),
        demande.getQuantite()
    );

    acheteur.crediterRessources(
        propose.getRessource(),
        propose.getQuantite()
    );

    // 7. Passer l'offre au statut CONCLUE
    offre.setStatut(StatutOffre.CONCLUE);

    // 8. Sauvegarder les royaumes et l'offre
    royaumeDAO.save(vendeur);
    royaumeDAO.save(acheteur);
    offreMarcheDAO.save(offre);
}
}
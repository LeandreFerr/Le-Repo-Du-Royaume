package royaume.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import royaume.dao.IDAOAttaque;
import royaume.dao.IDAOEmplacementCarte;
import royaume.dao.IDAOPartie;
import royaume.dao.IDAORoyaume;
import royaume.dto.QuantiteRessourceDTO;
import royaume.dto.request.LancerAttaqueRequest;
import royaume.dto.response.AttaqueResponse;
import royaume.dto.response.ContingentTroupeResponse;
import royaume.model.Partie;
import royaume.model.Royaume;
import royaume.model.militaire.Attaque;
import royaume.model.militaire.ContingentTroupe;
import royaume.model.militaire.StatutAttaque;

@Service
@Transactional(readOnly = true)
public class AttaqueService {

    private final IDAOAttaque daoAttaque;
    private final IDAORoyaume daoRoyaume;
    private final IDAOEmplacementCarte daoEmplacementCarte;
    private final IDAOPartie daoPartie;

    public AttaqueService(IDAOAttaque daoAttaque, IDAORoyaume daoRoyaume,
                          IDAOEmplacementCarte daoEmplacementCarte, IDAOPartie daoPartie) {
        this.daoAttaque = daoAttaque;
        this.daoRoyaume = daoRoyaume;
        this.daoEmplacementCarte = daoEmplacementCarte;
        this.daoPartie = daoPartie;
    }

    @Transactional
    public AttaqueResponse lancer(LancerAttaqueRequest request) {

        Royaume attaquant = trouverRoyaumePourEcriture(request.attaquantId());
        Royaume defenseur = trouverRoyaume(request.defenseurId());

        rattacherEmplacementSiAbsent(attaquant);
        rattacherEmplacementSiAbsent(defenseur);
        
        if (attaquant.estEnRuine()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un royaume en ruine ne peut pas attaquer.");
        }

        if (attaquant.getEmplacement() == null || defenseur.getEmplacement() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Les deux royaumes doivent être placés sur la carte.");
        }

        if (attaquant.getEmplacement().getCarte() == null
                || defenseur.getEmplacement().getCarte() == null
                || !attaquant.getEmplacement().getCarte().getId()
                        .equals(defenseur.getEmplacement().getCarte().getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Les deux royaumes doivent appartenir à la même partie.");
        }

        try {
            double distance = attaquant.getEmplacement().getCarte()
                    .calculerDistanceEntre(attaquant, defenseur);
            double vitesseJeu = daoPartie.findFirstByRoyaumeId(attaquant.getId())
                    .map(Partie::getVitesseJeu)
                    .filter(v -> Double.isFinite(v) && v > 0.0)
                    .orElse(1.0);

            Attaque attaque = attaquant.lancerAttaque(defenseur, request.troupes(), distance, LocalDateTime.now(), vitesseJeu);
            daoRoyaume.save(attaquant);
            return convertirEnResponse(daoAttaque.save(attaque));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage());
        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, exception.getMessage());
        }
    }
    
     
    
    private void rattacherEmplacementSiAbsent(Royaume royaume) {
        if (royaume.getEmplacement() == null && royaume.getId() != null) {
            daoEmplacementCarte.findByRoyaumeId(royaume.getId())
                    .ifPresent(royaume::setEmplacement);
        }
    }

    public List<Integer> listerIdsAttaquesEchues(LocalDateTime maintenant) {
        return daoAttaque.findByStatutIn(List.of(StatutAttaque.ALLER, StatutAttaque.RETOUR))
                .stream()
                .filter(a -> estAttaqueEchue(a, maintenant))
                .map(Attaque::getId)
                .toList();
    }

    @Transactional
    public boolean traiterAttaqueSiEchue(Integer attaqueId, LocalDateTime maintenant) {
        Attaque attaque = daoAttaque.findByIdForUpdate(attaqueId).orElse(null);
        if (attaque == null || !estAttaqueEchue(attaque, maintenant)) {
            return false;
        }

        verrouillerRoyaumesOrdonnes(attaque.getAttaquant().getId(), attaque.getDefenseur().getId());
        rattacherEmplacementSiAbsent(attaque.getAttaquant());
        rattacherEmplacementSiAbsent(attaque.getDefenseur());

        boolean modifie = false;
        if (attaque.getStatut() == StatutAttaque.ALLER && !maintenant.isBefore(attaque.getDateImpact())) {
            attaque.resoudreCombat();
            modifie = true;
        }
        if (attaque.getStatut() == StatutAttaque.RETOUR
                && attaque.getDateRetourPrevue() != null
                && !maintenant.isBefore(attaque.getDateRetourPrevue())) {
            attaque.receptionnerRetour();
            modifie = true;
        }

        if (modifie) {
            daoRoyaume.save(attaque.getAttaquant());
            daoRoyaume.save(attaque.getDefenseur());
            daoAttaque.save(attaque);
        }
        return modifie;
    }

    private boolean estAttaqueEchue(Attaque attaque, LocalDateTime maintenant) {
        if (attaque.getStatut() == StatutAttaque.ALLER && attaque.getDateImpact() != null) {
            return !maintenant.isBefore(attaque.getDateImpact());
        }
        if (attaque.getStatut() == StatutAttaque.RETOUR && attaque.getDateRetourPrevue() != null) {
            return !maintenant.isBefore(attaque.getDateRetourPrevue());
        }
        return false;
    }

    private void verrouillerRoyaumesOrdonnes(Integer id1, Integer id2) {
        if (id1 == null || id2 == null) {
            return;
        }
        if (id1.equals(id2)) {
            trouverRoyaumePourEcriture(id1);
            return;
        }
        if (id1 < id2) {
            trouverRoyaumePourEcriture(id1);
            trouverRoyaumePourEcriture(id2);
        } else {
            trouverRoyaumePourEcriture(id2);
            trouverRoyaumePourEcriture(id1);
        }
    }
    
    @Transactional
    public AttaqueResponse resoudreCombat(Integer attaqueId) {
        Attaque attaque = trouverEntitePourEcriture(attaqueId);

        verrouillerRoyaumesOrdonnes(attaque.getAttaquant().getId(), attaque.getDefenseur().getId());
        rattacherEmplacementSiAbsent(attaque.getAttaquant());
        rattacherEmplacementSiAbsent(attaque.getDefenseur());

        try {
            attaque.resoudreCombat();
            daoRoyaume.save(attaque.getAttaquant());
            daoRoyaume.save(attaque.getDefenseur());
            return convertirEnResponse(daoAttaque.save(attaque));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage());
        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, exception.getMessage());
        }
    }

    @Transactional
    public AttaqueResponse receptionnerRetour(Integer attaqueId) {
        Attaque attaque = trouverEntitePourEcriture(attaqueId);

        trouverRoyaumePourEcriture(attaque.getAttaquant().getId());
        rattacherEmplacementSiAbsent(attaque.getAttaquant());

        try {
            attaque.receptionnerRetour();
            daoRoyaume.save(attaque.getAttaquant());
            return convertirEnResponse(daoAttaque.save(attaque));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage());
        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, exception.getMessage());
        }
    }

    public AttaqueResponse trouverParId(Integer id) {
        return convertirEnResponse(trouverEntiteParId(id));
    }

    public List<AttaqueResponse> rechercher(StatutAttaque statut, Integer attaquantId, Integer defenseurId) {

        List<Attaque> attaques = (statut != null) ? daoAttaque.findByStatut(statut) : daoAttaque.findAll();

        return attaques.stream()
                .filter(a -> attaquantId == null || attaquantId.equals(a.getAttaquant().getId()))
                .filter(a -> defenseurId == null || defenseurId.equals(a.getDefenseur().getId()))
                .map(this::convertirEnResponse)
                .toList();
    }

    private Attaque trouverEntiteParId(Integer id) {
        return daoAttaque.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "L'attaque " + id + " n'existe pas."));
    }

    private Attaque trouverEntitePourEcriture(Integer id) {
        return daoAttaque.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "L'attaque " + id + " n'existe pas."));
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


    private AttaqueResponse convertirEnResponse(Attaque attaque) {

        List<ContingentTroupeResponse> troupes = attaque.getTroupesEnvoyees().stream()
                .map(this::convertirContingentEnResponse)
                .toList();

        List<QuantiteRessourceDTO> butin = attaque.getButin().stream()
                .map(qr -> new QuantiteRessourceDTO(qr.getRessource(), qr.getQuantite()))
                .toList();

        return new AttaqueResponse(
            attaque.getId(),
            attaque.getAttaquant().getId(),
            attaque.getAttaquant().getNom(),
            attaque.getDefenseur().getId(),
            attaque.getDefenseur().getNom(),
            troupes,
            butin,
            attaque.getDateDepart(),
            attaque.getDateImpact(),
            attaque.getDateRetourPrevue(),
            attaque.getTempsTrajet(),
            attaque.isVictoireAttaquant(),
            attaque.getStatut()
        );
    }

    private ContingentTroupeResponse convertirContingentEnResponse(ContingentTroupe c) {
        return new ContingentTroupeResponse(c.getType(), c.getQuantite());
    }
    
    public List<ContingentTroupeResponse> trouverTroupesDisponibles(Integer royaumeId) {
        Royaume royaume = trouverRoyaume(royaumeId);

        return royaume.getGarnison().stream()
                .map(this::convertirContingentEnResponse)
                .toList();
    }
    
    
    
}
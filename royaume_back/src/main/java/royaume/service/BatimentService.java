
package royaume.service;


import java.util.List;

import org.hibernate.Hibernate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import royaume.dao.IDAOBatiment;
import royaume.dao.IDAOChantierConstruction;
import royaume.dao.IDAORoyaume;

import royaume.dto.QuantiteRessourceDTO;

import royaume.dto.response.AmeliorationBatimentResponse;
import royaume.dto.response.BatimentResponse;
import royaume.dto.response.ModeleBatimentResponse;
import royaume.dto.response.ReparationBatimentResponse;

import royaume.model.Ressource;
import royaume.model.Royaume;

import royaume.model.batiment.Batiment;
import royaume.model.batiment.BatimentFactory;
import royaume.model.batiment.BatimentProduction;
import royaume.model.batiment.ChantierConstruction;
import royaume.model.batiment.Chateau;
import royaume.model.batiment.Maison;

@Service
public class BatimentService {

    private final IDAORoyaume royaumeDAO;
    private final IDAOBatiment batimentDAO;
    private final IDAOChantierConstruction chantierDAO;

    @Autowired
    private ObjectProvider<BatimentService> selfProvider;

    public BatimentService(
            IDAORoyaume royaumeDAO,
            IDAOBatiment batimentDAO,
            IDAOChantierConstruction chantierDAO) {

        this.royaumeDAO = royaumeDAO;
        this.batimentDAO = batimentDAO;
        this.chantierDAO = chantierDAO;
    }

    // =========================================
    // RECUPERATION DU ROYAUME
    // =========================================

    private Royaume recupererRoyaume(Integer id) {

        return royaumeDAO.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Royaume introuvable : " + id
            ));
    }

    private Royaume recupererRoyaumePourEcriture(Integer id) {

        return royaumeDAO.findByIdForUpdate(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Royaume introuvable : " + id
            ));
    }

    @Transactional(readOnly = true)
    public Integer trouverRoyaumeIdParBatiment(Integer batimentId) {
        Batiment batiment = trouverParId(batimentId);
        return batiment.getRoyaume().getId();
    }

    private ModeleBatimentResponse getModeleProduction(Ressource typeRessource) {
        if (typeRessource == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Le type de ressource est obligatoire."
            );
        }
        return switch (typeRessource) {
            case OR -> creerModeleMine();
            case NOURRITURE -> creerModeleTaverne();
            case BOIS -> creerModeleScierie();
            case PIERRE -> creerModeleCarriere();
        };
    }

    private void verifierEtDebiterConstruction(
            Royaume royaume,
            ModeleBatimentResponse modele,
            int ouvriers) {

        if (royaume.estEnRuine()) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Un royaume en ruine ne peut pas construire de bâtiment."
            );
        }

        if (royaume.getNiveau() < modele.niveauRoyaumeRequis()) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Niveau de royaume insuffisant (requis : " + modele.niveauRoyaumeRequis() + ")."
            );
        }

        if (ouvriers < modele.ouvriersMinimum()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Il faut au moins " + modele.ouvriersMinimum()
                    + " ouvrier(s) pour construire ce bâtiment."
            );
        }

        if (royaume.getPopulationDisponible() < ouvriers) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Population disponible insuffisante."
            );
        }

        for (QuantiteRessourceDTO cout : modele.coutConstruction()) {
            if (!royaume.aAssezDeRessources(cout.ressource(), cout.quantite())) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Ressources insuffisantes : " + cout.ressource()
                        + " (requis : " + cout.quantite() + ")."
                );
            }
        }

        for (QuantiteRessourceDTO cout : modele.coutConstruction()) {
            if (cout.quantite() > 0 && !royaume.debiterRessources(cout.ressource(), cout.quantite())) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Impossible de débiter la ressource : " + cout.ressource()
                );
            }
        }
    }

    // =========================================
    // CHATEAU INITIAL
    // =========================================

    @Transactional
    public Chateau creerChateauInitial(Integer royaumeId) {

        Royaume royaume = recupererRoyaume(royaumeId);

        return batimentDAO.findByRoyaume_Id(royaumeId)
            .orElseGet(() -> {

                Chateau chateau =
                    BatimentFactory.creerChateauInitial(royaume);

                return batimentDAO.save(chateau);
            });
    }

    // =========================================
    // CREATION MAISON
    // =========================================

    @Transactional
    public Maison creerMaison(
        Integer royaumeId,
        Integer id,
        String nom,
        int ouvriers) {

    Royaume royaume = recupererRoyaumePourEcriture(royaumeId);
    ModeleBatimentResponse modele = creerModeleMaison();

    verifierEtDebiterConstruction(royaume, modele, ouvriers);

    // Générer automatiquement le nom
    String nomMaison = genererNomMaison(royaumeId);

    Maison maison = BatimentFactory.creerMaison(
        royaume,
        id,
        nomMaison,
        modele.ouvriersMinimum(),
        ouvriers
    );

    // Sauvegarder la maison et le royaume (stocks & population)
    Maison maisonEnregistree = batimentDAO.save(maison);
    royaumeDAO.save(royaume);

    // Sauvegarder son chantier si non déjà persisté par cascade
    ChantierConstruction chantier =
        maisonEnregistree.getChantier();

    if (chantier != null && chantier.getId() == null) {
        chantierDAO.save(chantier);
    }

    return maisonEnregistree;
}

    // =========================================
    // CREATION BATIMENT PRODUCTION
    // =========================================

    @Transactional
    public BatimentProduction creerBatimentProduction(
            Integer royaumeId,
            Integer id,
            String nom,
            int pointsDeVie,
            Ressource typeRessource,
            int productionBaseHeure,
            int ouvriers) {

        Royaume royaume = recupererRoyaumePourEcriture(royaumeId);

        if (batimentDAO.findByRoyaume_IdAndTypeRessource(royaumeId, typeRessource).isPresent()) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Un bâtiment produit déjà cette ressource dans ce royaume."
            );
        }

        ModeleBatimentResponse modele = getModeleProduction(typeRessource);
        verifierEtDebiterConstruction(royaume, modele, ouvriers);

        String nomBatiment = (nom != null && !nom.isBlank()) ? nom.trim() : modele.nom();

        BatimentProduction batiment =
            BatimentFactory.creerBatimentProduction(
                royaume,
                id,
                nomBatiment,
                modele.pointsDeVie(),
                typeRessource,
                modele.productionBaseHeure(),
                modele.ouvriersMinimum(),
                ouvriers
            );

        BatimentProduction enregistre =
            batimentDAO.save(batiment);
        royaumeDAO.save(royaume);

        ChantierConstruction chantier =
            enregistre.getChantier();

        if (chantier != null && chantier.getId() == null) {
            chantierDAO.save(chantier);
        }

        return enregistre;
    }

private String genererNomMaison(Integer royaumeId) {

    List<Batiment> maisons =
        batimentDAO.findAllByRoyaume_Id(royaumeId);

    long nombreMaisons = maisons.stream()
        .filter(Maison.class::isInstance)
        .count();

    return "Maison " + convertirEnLettres(nombreMaisons);
}

private String convertirEnLettres(long nombre) {

    StringBuilder resultat = new StringBuilder();

    nombre++;

    while (nombre > 0) {
        nombre--;

        resultat.insert(
            0,
            (char) ('A' + nombre % 26)
        );

        nombre /= 26;
    }

    return resultat.toString();
}

    // =========================================
    // RECUPERATION BATIMENT
    // =========================================

    @Transactional(readOnly = true)
    public Batiment trouverParId(Integer id) {

        return batimentDAO.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Bâtiment introuvable : " + id
            ));
    }

    private Batiment recupererBatiment(Integer id) {
        return trouverParId(id);
    }

    // =========================================
    // AMELIORATION
    // =========================================

    public Batiment ameliorerBatiment(
            Integer batimentId,
            int ouvriersAssignes) {

        Integer royaumeId = batimentDAO.findRoyaumeIdById(batimentId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Bâtiment introuvable : " + batimentId
            ));

        BatimentService proxy = (selfProvider != null) ? selfProvider.getObject() : this;
        return proxy.ameliorerBatimentDansTransaction(royaumeId, batimentId, ouvriersAssignes);
    }

    @Transactional
    public Batiment ameliorerBatimentDansTransaction(
            Integer royaumeId,
            Integer batimentId,
            int ouvriersAssignes) {

        Royaume royaume = recupererRoyaumePourEcriture(royaumeId);
        Batiment batiment = batimentDAO.findByIdForUpdate(batimentId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Bâtiment introuvable : " + batimentId
            ));

        if (royaume.estEnRuine()) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Un royaume en ruine ne peut pas améliorer de bâtiment."
            );
        }

        try {
            batiment.ameliorer(ouvriersAssignes, royaume);
            royaumeDAO.save(royaume);
            return batimentDAO.save(batiment);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage());
        }
    }

    public BatimentResponse ameliorer(
            Integer batimentId,
            int ouvriers) {

        Integer royaumeId = batimentDAO.findRoyaumeIdById(batimentId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Bâtiment introuvable : " + batimentId
            ));

        BatimentService proxy = (selfProvider != null) ? selfProvider.getObject() : this;
        return proxy.ameliorerDansTransaction(royaumeId, batimentId, ouvriers);
    }

    @Transactional
    public BatimentResponse ameliorerDansTransaction(
            Integer royaumeId,
            Integer batimentId,
            int ouvriers) {

        return convertirEnResponse(ameliorerBatimentDansTransaction(royaumeId, batimentId, ouvriers));
    }

    // =========================================
    // REPARATION
    // =========================================

    public Batiment reparerBatiment(
            Integer batimentId,
            int montant,
            int ouvriersAssignes) {

        Integer royaumeId = batimentDAO.findRoyaumeIdById(batimentId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Bâtiment introuvable : " + batimentId
            ));

        BatimentService proxy = (selfProvider != null) ? selfProvider.getObject() : this;
        return proxy.reparerBatimentDansTransaction(royaumeId, batimentId, montant, ouvriersAssignes);
    }

    @Transactional
    public Batiment reparerBatimentDansTransaction(
            Integer royaumeId,
            Integer batimentId,
            int montant,
            int ouvriersAssignes) {

        Royaume royaume = recupererRoyaumePourEcriture(royaumeId);
        Batiment batiment = batimentDAO.findByIdForUpdate(batimentId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Bâtiment introuvable : " + batimentId
            ));

        if (royaume.estEnRuine()) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Un royaume en ruine ne peut pas réparer de bâtiment."
            );
        }

        try {
            batiment.reparer(montant, ouvriersAssignes, royaume);
            royaumeDAO.save(royaume);
            return batimentDAO.save(batiment);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage());
        }
    }

    public BatimentResponse reparer(
            Integer batimentId,
            int montant,
            int ouvriers) {

        Integer royaumeId = batimentDAO.findRoyaumeIdById(batimentId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Bâtiment introuvable : " + batimentId
            ));

        BatimentService proxy = (selfProvider != null) ? selfProvider.getObject() : this;
        return proxy.reparerDansTransaction(royaumeId, batimentId, montant, ouvriers);
    }

    @Transactional
    public BatimentResponse reparerDansTransaction(
            Integer royaumeId,
            Integer batimentId,
            int montant,
            int ouvriers) {

        return convertirEnResponse(reparerBatimentDansTransaction(royaumeId, batimentId, montant, ouvriers));
    }

    // =========================================
    // CREATION AVEC RETOUR DTO
    // =========================================

    @Transactional
    public BatimentResponse creerMaisonResponse(
            Integer royaumeId,
            String nom,
            int ouvriers) {

        Maison maison = creerMaison(
            royaumeId, null, nom, ouvriers
        );

        return convertirEnResponse(maison);
    }

    @Transactional
    public BatimentResponse creerProductionResponse(
            Integer royaumeId,
            String nom,
            int pointsDeVie,
            Ressource typeRessource,
            int productionBaseHeure,
            int ouvriers) {

        BatimentProduction batiment =
            creerBatimentProduction(
                royaumeId,
                null,
                nom,
                pointsDeVie,
                typeRessource,
                productionBaseHeure,
                ouvriers
            );

        return convertirEnResponse(batiment);
    }

    // =========================================
    // CATALOGUE DYNAMIQUE
    // =========================================

    @Transactional(readOnly = true)
    public List<ModeleBatimentResponse> getCatalogueBatiments(
            Integer royaumeId) {

        recupererRoyaume(royaumeId);

        List<Batiment> existants =
            batimentDAO.findAllByRoyaume_Id(royaumeId);

        boolean possedeMine =
            possedeProduction(existants, Ressource.OR);

        boolean possedeTaverne =
            possedeProduction(existants, Ressource.NOURRITURE);

        boolean possedeScierie =
            possedeProduction(existants, Ressource.BOIS);

        boolean possedeCarriere =
            possedeProduction(existants, Ressource.PIERRE);

        List<ModeleBatimentResponse> catalogue =
            new java.util.ArrayList<>();

        // Maison toujours disponible, sans limite

        catalogue.add(creerModeleMaison());

        // Mine

        if (!possedeMine) {
            catalogue.add(creerModeleMine());
        }

        // Taverne

        if (!possedeTaverne) {
            catalogue.add(creerModeleTaverne());
        }

        // Scierie

        if (!possedeScierie) {
            catalogue.add(creerModeleScierie());
        }

        // Carrière

        if (!possedeCarriere) {
            catalogue.add(creerModeleCarriere());
        }

        return catalogue;
    }

    // =========================================
    // VERIFICATION PRODUCTION EXISTANTE
    // =========================================

    private boolean possedeProduction(
            List<Batiment> batiments,
            Ressource ressource) {

        return batiments.stream()
            .filter(BatimentProduction.class::isInstance)
            .map(BatimentProduction.class::cast)
            .anyMatch(b -> b.getTypeRessource() == ressource);
    }

    // =========================================
    // MODELE MAISON
    // =========================================

    private ModeleBatimentResponse creerModeleMaison() {

        return new ModeleBatimentResponse(
            "MAISON",
            "Maison",
            "Augmente la capacité d'accueil de votre royaume.",
            "/img/batiments/maison.svg",
            "MAISON",
            1,
            2,
            120,
            200,
            null,
            0,
            List.of(
                new QuantiteRessourceDTO(Ressource.BOIS, 100),
                new QuantiteRessourceDTO(Ressource.PIERRE, 50)
            )
        );
    }

    // =========================================
    // MODELE MINE
    // =========================================

    private ModeleBatimentResponse creerModeleMine() {

        return new ModeleBatimentResponse(
            "MINE",
            "Mine",
            "Permet d'extraire de l'or.",
            "/img/batiments/mine.svg",
            "PRODUCTION",
            1,
            5,
            180,
            500,
            Ressource.OR,
            10,
            List.of(
                new QuantiteRessourceDTO(Ressource.BOIS, 300),
                new QuantiteRessourceDTO(Ressource.PIERRE, 200)
            )
        );
    }

    // =========================================
    // MODELE TAVERNE
    // =========================================

    private ModeleBatimentResponse creerModeleTaverne() {

        return new ModeleBatimentResponse(
            "TAVERNE",
            "Taverne",
            "Permet de produire de la nourriture.",
            "/img/batiments/taverne.svg",
            "PRODUCTION",
            1,
            3,
            180,
            350,
            Ressource.NOURRITURE,
            20,
            List.of(
                new QuantiteRessourceDTO(Ressource.BOIS, 200),
                new QuantiteRessourceDTO(Ressource.PIERRE, 100)
            )
        );
    }

    // =========================================
    // MODELE SCIERIE
    // =========================================

    private ModeleBatimentResponse creerModeleScierie() {

        return new ModeleBatimentResponse(
            "SCIERIE",
            "Scierie",
            "Permet de produire du bois.",
            "/img/batiments/scierie.svg",
            "PRODUCTION",
            1,
            3,
            180,
            350,
            Ressource.BOIS,
            20,
            List.of(
                new QuantiteRessourceDTO(Ressource.PIERRE, 150),
                new QuantiteRessourceDTO(Ressource.OR, 50)
            )
        );
    }

    // =========================================
    // MODELE CARRIERE
    // =========================================

    private ModeleBatimentResponse creerModeleCarriere() {

        return new ModeleBatimentResponse(
            "CARRIERE",
            "Carrière",
            "Permet d'extraire de la pierre.",
            "/img/batiments/carriere.svg",
            "PRODUCTION",
            1,
            3,
            180,
            350,
            Ressource.PIERRE,
            20,
            List.of(
                new QuantiteRessourceDTO(Ressource.BOIS, 200),
                new QuantiteRessourceDTO(Ressource.OR, 50)
            )
        );
    }

    // =========================================
    // PREVISUALISATION AMELIORATION
    // =========================================

    @Transactional(readOnly = true)
    public AmeliorationBatimentResponse getAmeliorationBatiment(
            Integer id) {

        Batiment batiment = trouverParId(id);

        int niveauSuivant = batiment.getNiveau() + 1;

        Chateau chateau = batiment.getRoyaume().getChateau();

        if (chateau == null) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Château introuvable pour ce royaume."
            );
        }

        int niveauChateauRequis = niveauSuivant;

        return new AmeliorationBatimentResponse(
            batiment.getId(),
            batiment.getNiveau(),
            niveauSuivant,
            niveauChateauRequis,
            batiment.getCoutAmelioration(),
            batiment instanceof Chateau
                ? 0
                : batiment.getTempsConstructionBase(),
            1
        );
    }

    // =========================================
    // PREVISUALISATION REPARATION
    // =========================================

    @Transactional(readOnly = true)
    public ReparationBatimentResponse getReparationBatiment(
            Integer id) {

        Batiment batiment = trouverParId(id);

        return new ReparationBatimentResponse(
            batiment.getId(),
            batiment.getPointsDeVie(),
            batiment.getPointsDeVieMax(),
            batiment.getTempsConstructionBase(),
            1
        );
    }

    // =========================================
    // CONVERSION DTO
    // =========================================

    private BatimentResponse convertirEnResponse(Batiment b) {

        Batiment reel = (Batiment) Hibernate.unproxy(b);

        BatimentProduction prod =
            reel instanceof BatimentProduction bp ? bp : null;

        Maison maison =
            reel instanceof Maison m ? m : null;

        Chateau chateau =
            reel instanceof Chateau c ? c : null;

        String type;

        if (chateau != null) {
            type = "CHATEAU";
        } else if (maison != null) {
            type = "MAISON";
        } else if (prod != null) {
            type = "PRODUCTION";
        } else {
            throw new IllegalStateException(
                "Type de bâtiment inconnu : " + reel.getClass().getName()
            );
        }

        return new BatimentResponse(
            reel.getId(),
            reel.getNom(),
            type,
            reel.getNiveau(),
            reel.getPointsDeVie(),
            reel.getPointsDeVieMax(),
            reel.isEnConstruction(),
            reel.getMontantReparationEnCours(),
            reel.getRoyaume().getId(),

            prod != null ? prod.getTypeRessource() : null,
            prod != null ? prod.getProductionBaseHeure() : null,

            maison != null ? maison.getBonusPropre() : null,

            chateau != null ? chateau.getNiveauPalierDebloque() : null,
            chateau != null ? chateau.getBonusDefenseRoyaume() : null
        );
    }
}

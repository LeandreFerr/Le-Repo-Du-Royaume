package royaume.model.batiment;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import royaume.model.QuantiteRessource;
import royaume.model.Ressource;
import royaume.model.Royaume;

@Entity
@Table(name = "batiment")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Batiment {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	protected Integer id;
	@Column(nullable = false)
	@NotBlank
	@Size(min=2, max=50)
	protected String nom;
	@Column(nullable = false)
	@Min(1)
	@Max(10)
	protected int niveau = 1;
	@Column(name = "point_de_vie", nullable = false)
	@PositiveOrZero
	protected int pointsDeVie;
	@Column(name = "point_de_vie_max", nullable = false)
	@Positive
	protected int pointsDeVieMax;
	@Column(name = "en_construction", nullable = false)
	protected boolean enConstruction = false; // A passer à true dans Chantier mais là init à false.
	
	@OneToOne(mappedBy = "batiment",
		      cascade = CascadeType.ALL,
		      orphanRemoval = true,
		      fetch = FetchType.LAZY)
	private ChantierConstruction chantier; // ça c'est optionnel ET nullable :  quand ya pas besion ;  on peut le mettre null
	
	@Column(name = "montant_reparation_en_cours", nullable = false)
	protected int montantReparationEnCours = 0;
	
	/////////////////////////
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "royaume_id", nullable = false)
	protected Royaume royaume;
	//////////////////////////////////////////////////////
	/// 
	public Batiment(Integer id, String nom, int niveau, int pointsDeVie, int pointsDeVieMax, boolean enConstruction) {
		this.id = id;
		this.nom = nom;
		this.niveau = niveau;
		this.pointsDeVie = pointsDeVie;
		this.pointsDeVieMax = pointsDeVieMax;
		this.enConstruction = enConstruction;
	}

	public Batiment() {
	}

	public Integer getId() {
		return id;
	}

	public void setId(Integer id) {
		this.id = id;
	}

	public String getNom() {
		return nom;
	}

	public void setNom(String nom) {
		this.nom = nom;
	}

	public int getNiveau() {
		return niveau;
	}

	public void setNiveau(int niveau) {
		this.niveau = niveau;
	}

	public int getPointsDeVie() {
		return pointsDeVie;
	}

	public void setPointsDeVie(int pointsDeVie) {
		this.pointsDeVie = pointsDeVie;
	}

	public int getPointsDeVieMax() {
		return pointsDeVieMax;
	}

	public void setPointsDeVieMax(int pointsDeVieMax) {
		this.pointsDeVieMax = pointsDeVieMax;
	}

	public boolean isEnConstruction() {
		return enConstruction;
	}

	public void setEnConstruction(boolean enConstruction) {
		this.enConstruction = enConstruction;
	}
	
	public ChantierConstruction getChantier() {
	    return chantier;
	}

	public void setChantier(ChantierConstruction chantier) {
	    this.chantier = chantier;
	}
	
	public int getMontantReparationEnCours() {
		return montantReparationEnCours;
	}

	public void setMontantReparationEnCours(int montantReparationEnCours) {
		this.montantReparationEnCours = montantReparationEnCours;
	}
	
	public Royaume getRoyaume() {
		return royaume;
	}

	public void setRoyaume(Royaume royaume) {
		this.royaume = royaume;
	}

	
	//___________________________________________________________________
	
	


	
	public void subirDegats(int degats) {
	
	    if (degats < 0) {
	        throw new IllegalArgumentException(
	            "Dégâts négatifs interdits"
	        );
	    }
	
	    pointsDeVie = Math.max(0, pointsDeVie - degats);
	}

	

	
	//___________________________________

	 // Attention la fonction reparer va avec la fonction verifierEtFinaliserReparation
	// Ne pas mélanger avec fonction construire un bâtiment ! 
	public void reparer(int montant, int nbouvriersAssignes, Royaume royaume) {
		
		if (this.isEnConstruction()) {
		    throw new IllegalStateException(
		        "Impossible de réparer : le bâtiment est déjà en construction."
		    );
		}

		  
		 if (montant < 0) {
	            throw new IllegalArgumentException("Réparation négative interdite");
	        }
		
		if (nbouvriersAssignes < 1) {
	        throw new IllegalArgumentException("Il faut au moins 1 ouvrier pour réparer.");
	    }
		
       this.montantReparationEnCours = montant;
        
        // On passe bien nbouvriersAssignes au lieu de 1,1 en dur
        this.chantier = new ChantierConstruction(null, this, royaume,1, nbouvriersAssignes, this.getTempsConstructionBase(), false);
        this.enConstruction = true; // S'assurer que le bâtiment passe en construction pour la réparation
    }

	
	/*public void verifierEtFinaliserReparation() {
	   
	    if (this.enConstruction && this.chantier != null && this.chantier.estPretAAchever()) {
	        
	        this.pointsDeVie = Math.min(this.pointsDeVieMax, this.pointsDeVie + this.montantReparationEnCours);
	        this.montantReparationEnCours = 0; // On remet à zéro

	        this.chantier.finaliser(); // ou ta logique de fin
	    }
	}*/
	
	
	public boolean estOperationnel() {
		
		// renvoie true si pointsDeVie > 0 AND !enConstruction : 
		
        return pointsDeVie > 0 && !enConstruction;
	}
	
	//______________________
	
	public void ameliorer(int nbouvriersAssignes, Royaume royaume) {
		if (this instanceof Chateau) {
		    throw new IllegalStateException(
		        "Impossible d'améliorer le château directement : améliorez le niveau du royaume."
		    );
		}
		if (niveau >= 10) {
		    throw new IllegalStateException(
		        "Le bâtiment a déjà atteint le niveau maximum (10)."
		    );
		}
		if (this.isEnConstruction()) {
		    throw new IllegalStateException(
		        "Impossible d'améliorer : le bâtiment est déjà en construction."
		    );
		}
		
		if (nbouvriersAssignes < 1) {
	       
	        throw new IllegalArgumentException("Il faut au moins 1 ouvrier pour améliorer.");
	    }
		
		// Si ce n'est pas le château, on vérifie qu'on ne dépasse pas le palier autorisé
		if (!(this instanceof Chateau)
		        && niveau >= royaume.getChateau().getNiveauPalierDebloque()) {

		    throw new IllegalStateException(
		        "Impossible d'améliorer : le niveau du bâtiment ne peut pas dépasser le niveau du château."
		    );
		}
	    
	    //  Vérifier si le royaume a assez de ressources pour le coût d'amélioration
	    List<QuantiteRessource> couts = getCoutAmelioration();
	    for (QuantiteRessource cout : couts) {
	        if (!royaume.aAssezDeRessources(cout.getRessource(), cout.getQuantite())) {
	            throw new IllegalStateException("Ressources insuffisantes pour améliorer le bâtiment ");
	        }
	    }
	    
	    // Débiter les ressources du royaume
	    
	    for (QuantiteRessource cout : couts) {
	       royaume.debiterRessources(cout.getRessource(), cout.getQuantite());
	    }
	    
	    this.chantier = new ChantierConstruction(null, this, royaume,1, nbouvriersAssignes, this.getTempsConstructionBase(), true);
        this.enConstruction = true; //
        
	}
	//////////////////////////////////////////////
	/// 
    /// // Version qui sera appelée quand le chantier se finalise
	public void acheverAmelioration(Royaume royaume) {

	    if (royaume == null) {
	        throw new IllegalArgumentException(
	            "Le royaume ne peut pas être null."
	        );
	    }

	    if (this instanceof Chateau) {
	        throw new IllegalStateException(
	            "Impossible d'améliorer le château directement : améliorez le niveau du royaume."
	        );
	    }

	    if (niveau >= 10) {
	        throw new IllegalStateException(
	            "Le bâtiment a déjà atteint le niveau maximum (10)."
	        );
	    }

	    if (!(this instanceof Chateau)
	            && niveau >= royaume.getChateau().getNiveauPalierDebloque()) {

	        throw new IllegalStateException(
	            "Impossible d'améliorer : le niveau du bâtiment ne peut pas dépasser le niveau du château."
	        );
	    }

	    niveau++;

	    pointsDeVieMax = calculerPointsDeVieMax();
	    pointsDeVie = pointsDeVieMax;
	}

	public void apresFinalisationChantier(Royaume royaume) {
		// Hook polymorphique (surchargé par Maison) pour rester compatible avec les proxys Hibernate LAZY
	}
	
	
	
	protected int calculerPointsDeVieMax() {
        return 50 * niveau;                        // PVmax = 50 * niveau du batiment
    }
	//______________________


	public abstract List<QuantiteRessource> getCoutAmelioration();

	public List<QuantiteRessource> getRessourceManquanteAmelioration(Royaume royaume) {
	    List<QuantiteRessource> ressourcesManquantes = new ArrayList<>();
	    List<QuantiteRessource> couts = getCoutAmelioration(); // Appellera la bonne version selon la fille (Mine, Carriere...)

	    for (QuantiteRessource cout : couts) {
	        Ressource ressource = cout.getRessource();
	        int quantiteRequise = cout.getQuantite();

	        int quantitePossedee = royaume.getRessources().stream()
	                .filter(r -> r.getRessource() == ressource)
	                .mapToInt(QuantiteRessource::getQuantite)
	                .findFirst()
	                .orElse(0);

	        if (quantitePossedee < quantiteRequise) {
	            int manque = quantiteRequise - quantitePossedee;
	            ressourcesManquantes.add(new QuantiteRessource(manque, ressource));
	        }
	    }

	    return ressourcesManquantes;
	}
	
	public abstract int getTempsConstructionBase() ;
	//  durée de base en secondes ou ticks
	
}

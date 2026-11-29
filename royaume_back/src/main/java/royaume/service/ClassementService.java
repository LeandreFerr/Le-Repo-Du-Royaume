package royaume.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import royaume.dao.IDAOPartie;
import royaume.dao.IDAORoyaume;
import royaume.dao.IDAOUtilisateur;
import royaume.dto.response.ClassementJoueurResponse;
import royaume.model.Partie;
import royaume.model.QuantiteRessource;
import royaume.model.Royaume;
import royaume.model.Ressource;
import royaume.model.Utilisateur;

@Service
public class ClassementService {

    private final IDAOPartie partieDAO;
    private final IDAORoyaume royaumeDAO;
    private final IDAOUtilisateur utilisateurDAO;

    public ClassementService(
        IDAOPartie partieDAO,
        IDAORoyaume royaumeDAO,
        IDAOUtilisateur utilisateurDAO
    ) {
        this.partieDAO = partieDAO;
        this.royaumeDAO = royaumeDAO;
        this.utilisateurDAO = utilisateurDAO;
    }

    @Transactional(readOnly = true)
    public List<ClassementJoueurResponse> obtenirClassement() {
        return classerRoyaumes(royaumeDAO.findAll());
    }

    @Transactional(readOnly = true)
    public List<ClassementJoueurResponse> obtenirClassementParPartie(
        Integer partieId
    ) {

        Partie partie = partieDAO.findById(partieId)
            .orElseThrow(() ->
                new RuntimeException("Partie introuvable : " + partieId)
            );

        return classerRoyaumes(partie.getRoyaumes());
    }

    private List<ClassementJoueurResponse> classerRoyaumes(List<Royaume> royaumes) {
        List<ClassementJoueurResponse> classement =
            royaumes.stream()
                .map(royaume -> Map.entry(royaume, creerLigneClassement(royaume)))
                .sorted(
                    Comparator.comparingInt(
                        (Map.Entry<Royaume, ClassementJoueurResponse> e) -> e.getValue().niveau()
                    ).reversed()
                    .thenComparing(
                        Comparator.comparingInt(
                            (Map.Entry<Royaume, ClassementJoueurResponse> e) -> e.getValue().population()
                        ).reversed()
                    )
                    .thenComparing(
                        Comparator.comparingInt(
                            (Map.Entry<Royaume, ClassementJoueurResponse> e) -> e.getValue().or()
                        ).reversed()
                    )
                    .thenComparing(
                        e -> e.getKey().getDateAtteinteNiveau(),
                        Comparator.nullsLast(Comparator.naturalOrder())
                    )
                )
                .map(Map.Entry::getValue)
                .toList();

        return java.util.stream.IntStream.range(0, classement.size())
            .mapToObj(i -> {
                ClassementJoueurResponse ligne = classement.get(i);

                return new ClassementJoueurResponse(
                    ligne.pseudoJoueur(),
                    ligne.nomRoyaume(),
                    ligne.niveau(),
                    ligne.population(),
                    ligne.or(),
                    i + 1
                );
            })
            .toList();
    }

    private ClassementJoueurResponse creerLigneClassement(
        Royaume royaume
    ) {

        Utilisateur utilisateur = utilisateurDAO
            .findByRoyaume(royaume)
            .orElse(null);

        int or = royaume.getRessources().stream()
            .filter(r -> r.getRessource() == Ressource.OR)
            .mapToInt(QuantiteRessource::getQuantite)
            .findFirst()
            .orElse(0);

        int population =
            royaume.getPopulationDisponible()
            + royaume.getPopulationOuvriere()
            + royaume.getPopulationEnEntrainement()
            + royaume.getPopulationMilitaire();

        return new ClassementJoueurResponse(
            utilisateur != null ? utilisateur.getPseudo() : "Joueur inconnu",
            royaume.getNom(),
            royaume.getNiveau(),
            population,
            or,
            null
        );
    }
}
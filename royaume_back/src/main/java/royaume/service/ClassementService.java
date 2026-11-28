package royaume.service;

import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import royaume.dao.IDAOPartie;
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
    private final IDAOUtilisateur utilisateurDAO;

    public ClassementService(
        IDAOPartie partieDAO,
        IDAOUtilisateur utilisateurDAO
    ) {
        this.partieDAO = partieDAO;
        this.utilisateurDAO = utilisateurDAO;
    }

    @Transactional(readOnly = true)
    public List<ClassementJoueurResponse> obtenirClassement() {
        // À définir : classement général toutes parties confondues.
        return List.of();
    }

    @Transactional(readOnly = true)
    public List<ClassementJoueurResponse> obtenirClassementParPartie(
        Integer partieId
    ) {

        Partie partie = partieDAO.findById(partieId)
            .orElseThrow(() ->
                new RuntimeException("Partie introuvable : " + partieId)
            );

        List<ClassementJoueurResponse> classement =
            partie.getRoyaumes().stream()
                .map(royaume -> creerLigneClassement(royaume))
                .sorted(
                    Comparator.comparingInt(
                        ClassementJoueurResponse::niveau
                    ).reversed()
                    .thenComparing(
                        Comparator.comparingInt(
                            ClassementJoueurResponse::population
                        ).reversed()
                    )
                    .thenComparing(
                        Comparator.comparingInt(
                            ClassementJoueurResponse::or
                        ).reversed()
                    )
                )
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
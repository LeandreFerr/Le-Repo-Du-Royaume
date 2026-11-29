package royaume.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import royaume.dao.IDAOPartie;
import royaume.dao.IDAORoyaume;
import royaume.dao.IDAOUtilisateur;
import royaume.dto.response.ClassementJoueurResponse;
import royaume.model.Partie;
import royaume.model.QuantiteRessource;
import royaume.model.Ressource;
import royaume.model.Royaume;
import royaume.model.Utilisateur;
import royaume.model.peuple.Canards;

@ExtendWith(MockitoExtension.class)
class ClassementServiceTest {

    @Mock
    private IDAOPartie partieDAO;

    @Mock
    private IDAORoyaume royaumeDAO;

    @Mock
    private IDAOUtilisateur utilisateurDAO;

    @InjectMocks
    private ClassementService classementService;

    @Test
    void obtenirClassementParPartie_devraitTrierParNiveauPopulationOrEtDateAtteinteNiveau() {
        Royaume rNiveauMax = creerRoyaume(1, "Royaume Top", 3, 120, 50, LocalDateTime.of(2026, 11, 28, 12, 0));
        Royaume rPopMax = creerRoyaume(2, "Royaume Pop", 2, 200, 10, LocalDateTime.of(2026, 11, 28, 15, 0));
        Royaume rOrMax = creerRoyaume(3, "Royaume Or", 2, 150, 300, LocalDateTime.of(2026, 11, 28, 14, 0));
        Royaume rDatePlusTot = creerRoyaume(4, "Royaume Ancien", 2, 150, 100, LocalDateTime.of(2026, 11, 28, 10, 0));
        Royaume rDatePlusTard = creerRoyaume(5, "Royaume Recent", 2, 150, 100, LocalDateTime.of(2026, 11, 28, 11, 0));
        Royaume rDateNull = creerRoyaume(6, "Royaume SansDate", 2, 150, 100, null);

        Partie partie = new Partie("Partie Test", 1.0, 6);
        partie.setId(42);
        List.of(rDateNull, rDatePlusTard, rOrMax, rDatePlusTot, rPopMax, rNiveauMax)
            .forEach(partie::inscrireRoyaume);

        when(partieDAO.findById(42)).thenReturn(Optional.of(partie));
        when(utilisateurDAO.findByRoyaume(rNiveauMax)).thenReturn(Optional.of(utilisateur("Alice", rNiveauMax)));
        when(utilisateurDAO.findByRoyaume(rPopMax)).thenReturn(Optional.of(utilisateur("Bob", rPopMax)));
        when(utilisateurDAO.findByRoyaume(rOrMax)).thenReturn(Optional.of(utilisateur("Charlie", rOrMax)));
        when(utilisateurDAO.findByRoyaume(rDatePlusTot)).thenReturn(Optional.of(utilisateur("Diane", rDatePlusTot)));
        when(utilisateurDAO.findByRoyaume(rDatePlusTard)).thenReturn(Optional.of(utilisateur("Eve", rDatePlusTard)));
        when(utilisateurDAO.findByRoyaume(rDateNull)).thenReturn(Optional.empty());

        List<ClassementJoueurResponse> resultat = classementService.obtenirClassementParPartie(42);

        assertEquals(6, resultat.size());
        assertEquals(List.of("Royaume Top", "Royaume Pop", "Royaume Or", "Royaume Ancien", "Royaume Recent", "Royaume SansDate"),
                resultat.stream().map(ClassementJoueurResponse::nomRoyaume).toList());
        assertEquals(List.of(1, 2, 3, 4, 5, 6),
                resultat.stream().map(ClassementJoueurResponse::position).toList());
        assertEquals("Alice", resultat.get(0).pseudoJoueur());
        assertEquals("Joueur inconnu", resultat.get(5).pseudoJoueur());
    }

    @Test
    void obtenirClassementParPartie_devraitLeverException_quandPartieInexistante() {
        when(partieDAO.findById(999)).thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
            RuntimeException.class,
            () -> classementService.obtenirClassementParPartie(999)
        );

        assertEquals("Partie introuvable : 999", exception.getMessage());
    }

    @Test
    void obtenirClassement_devraitRetournerClassementGlobalViaRoyaumeDAO() {
        Royaume r1 = creerRoyaume(1, "Canardia", 1, 100, 40, LocalDateTime.of(2026, 11, 28, 9, 0));
        Royaume r2 = creerRoyaume(2, "Licornie", 4, 250, 900, LocalDateTime.of(2026, 11, 28, 12, 0));

        when(royaumeDAO.findAll()).thenReturn(List.of(r1, r2));
        when(utilisateurDAO.findByRoyaume(r1)).thenReturn(Optional.of(utilisateur("Joueur1", r1)));
        when(utilisateurDAO.findByRoyaume(r2)).thenReturn(Optional.of(utilisateur("Joueur2", r2)));

        List<ClassementJoueurResponse> resultat = classementService.obtenirClassement();

        assertEquals(2, resultat.size());
        assertEquals("Licornie", resultat.get(0).nomRoyaume());
        assertEquals(1, resultat.get(0).position());
        assertEquals("Canardia", resultat.get(1).nomRoyaume());
        assertEquals(2, resultat.get(1).position());
    }

    private static Royaume creerRoyaume(
        int id,
        String nom,
        int niveau,
        int populationDisponible,
        int or,
        LocalDateTime dateAtteinteNiveau
    ) {
        Royaume royaume = new Royaume(
            id,
            nom,
            new Canards(),
            1,
            populationDisponible,
            0,
            0,
            0,
            false,
            List.of(new QuantiteRessource(or, Ressource.OR))
        );
        if (niveau > 1) {
            royaume.setNiveau(niveau);
        }
        try {
            var champDate = Royaume.class.getDeclaredField("dateAtteinteNiveau");
            champDate.setAccessible(true);
            champDate.set(royaume, dateAtteinteNiveau);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return royaume;
    }

    private static Utilisateur utilisateur(String pseudo, Royaume royaume) {
        return new Utilisateur(null, pseudo, pseudo.toLowerCase() + "@test.fr", "secret123", false, false, royaume);
    }
}

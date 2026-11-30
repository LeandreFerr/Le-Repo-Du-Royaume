package royaume.model.ticker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import royaume.model.Partie;
import royaume.model.QuantiteRessource;
import royaume.model.Ressource;
import royaume.model.Royaume;
import royaume.model.StatutPartie;
import royaume.model.batiment.BatimentFactory;
import royaume.model.batiment.BatimentProduction;
import royaume.model.batiment.ChantierConstruction;
import royaume.model.batiment.Maison;
import royaume.model.militaire.Attaque;
import royaume.model.militaire.ContingentTroupe;
import royaume.model.militaire.StatutAttaque;
import royaume.model.militaire.TypeTroupe;
import royaume.model.peuple.Canards;
import royaume.model.peuple.Gobelins;
import royaume.model.peuple.Population;

@DisplayName("Tests unitaires — MoteurJeu (Simulation du temps / Ticker)")
class MoteurJeuTest {

    private static final LocalDateTime DATE_DEPART = LocalDateTime.of(2026, 11, 23, 12, 0, 0);
    private static final Population PEUPLE_A = new Canards(1, "Canards", "Archiduc", 0.05);
    private static final Population PEUPLE_B = new Gobelins(2, "Gobelins", "Chef", 0.0);

    private HorlogeJeu horloge;
    private Partie partie;
    private Royaume royaumeA;
    private Royaume royaumeB;
    private MoteurJeu moteur;

    @BeforeEach
    void setUp() {
        horloge = new HorlogeJeu(DATE_DEPART);

        royaumeA = new Royaume(1, "Avalon", PEUPLE_A, 1, 100, 0, 0, 0, false, new ArrayList<>());
        royaumeB = new Royaume(2, "Mordor", PEUPLE_B, 1, 100, 0, 0, 0, false, new ArrayList<>());

        viderRessources(royaumeA);
        viderRessources(royaumeB);

        partie = new Partie(
                1, "Partie Test", DATE_DEPART, 1.0, 10,
                null, null, new ArrayList<>(), new ArrayList<>(), StatutPartie.EN_ATTENTE
        );
        partie.inscrireRoyaume(royaumeA);
        partie.inscrireRoyaume(royaumeB);
        partie.demarrer();

        moteur = new MoteurJeu(partie, horloge);
    }

    /** Les royaumes demarrent avec des ressources initiales : on repart de zero pour ces tests de production. */
    private static void viderRessources(Royaume royaume) {
        royaume.setRessources(java.util.Arrays.stream(Ressource.values())
                .map(r -> new QuantiteRessource(0, r))
                .toList());
    }

    private static int getStock(Royaume royaume, Ressource type) {
        return royaume.getRessources().stream()
                .filter(r -> r.getRessource() == type)
                .mapToInt(QuantiteRessource::getQuantite)
                .sum();
    }

    private static int getEffectifGarnison(Royaume royaume, TypeTroupe type) {
        return royaume.getGarnison().stream()
                .filter(c -> c.getType() == type)
                .mapToInt(ContingentTroupe::getQuantite)
                .sum();
    }

    // =========================================================================
    // 1. Constructeur, validations & avance de l'horloge
    // =========================================================================

    @Nested
    @DisplayName("Constructeur, addAttaque et executerTick")
    class InvariantsTests {

        @Test
        @DisplayName("Le constructeur rejette une partie ou une horloge null")
        void testConstructeurRejetteNull() {
            assertThrows(IllegalArgumentException.class, () -> new MoteurJeu(null, horloge));
            assertThrows(IllegalArgumentException.class, () -> new MoteurJeu(partie, null));
        }

        @Test
        @DisplayName("addAttaque(null) lève IllegalArgumentException")
        void testAddAttaqueNull() {
            assertThrows(IllegalArgumentException.class, () -> moteur.addAttaque(null));
        }

        @Test
        @DisplayName("Les setters rejettent partie, horloge ou liste d'attaques null")
        void testSettersRejettentNull() {
            assertThrows(IllegalArgumentException.class, () -> moteur.setPartie(null));
            assertThrows(IllegalArgumentException.class, () -> moteur.setHorloge(null));
            assertThrows(IllegalArgumentException.class, () -> moteur.setAttaques(null));
        }

        @Test
        @DisplayName("executerTick() rejette une durée null ou négative")
        void testExecuterTickDureeInvalide() {
            assertThrows(IllegalArgumentException.class, () -> moteur.executerTick(null));
            assertThrows(IllegalArgumentException.class, () -> moteur.executerTick(Duration.ofMinutes(-10)));
            assertEquals(DATE_DEPART, horloge.getTempsCourant());
        }

        @Test
        @DisplayName("executerTick() fait bien avancer le temps courant de l'horloge")
        void testExecuterTickAvanceHorloge() {
            moteur.executerTick(Duration.ofMinutes(15));

            assertEquals(DATE_DEPART.plusMinutes(15), horloge.getTempsCourant());
        }
    }

    // =========================================================================
    // 2. Production passive de ressources
    // =========================================================================

    @Nested
    @DisplayName("Production passive de ressources")
    class ProductionPassiveTests {

        @Test
        @DisplayName("Avancer d'1 heure augmente exactement le stock de productionBaseHeure")
        void testProductionUneHeureExacte() {
            BatimentProduction mine = BatimentFactory.creerBatimentProduction(
                    royaumeA, 10, "Mine d'or", 2500, Ressource.OR, 100, 1
            );
            // Rendre la mine opérationnelle avant le tick
            mine.getChantier().finaliser(mine.getChantier().getDateFinPrevue());

            moteur.executerTick(Duration.ofHours(1));

            assertEquals(100, getStock(royaumeA, Ressource.OR));
            assertEquals(0, getStock(royaumeB, Ressource.OR));
        }

        @Test
        @DisplayName("Avancer de 30 minutes crédite la moitié de la production horaire")
        void testProductionDemiHeure() {
            BatimentProduction scierie = BatimentFactory.creerBatimentProduction(
                    royaumeA, 11, "Scierie", 2000, Ressource.BOIS, 60, 1
            );
            scierie.getChantier().finaliser(scierie.getChantier().getDateFinPrevue());

            moteur.executerTick(Duration.ofMinutes(30));

            assertEquals(30, getStock(royaumeA, Ressource.BOIS));
        }

        @Test
        @DisplayName("Un bâtiment en construction ne produit aucune ressource")
        void testBatimentEnConstructionNeProduitPas() {
            BatimentProduction mine = BatimentFactory.creerBatimentProduction(
                    royaumeA, 12, "Mine en travaux", 2500, Ressource.OR, 100, 1
            );
            // On cale l'horloge sur le début du chantier et on n'avance que d'1 minute (< 3 min)
            horloge.initialiser(mine.getChantier().getDateDebut());

            moteur.executerTick(Duration.ofMinutes(1));

            assertTrue(mine.isEnConstruction());
            assertEquals(0, getStock(royaumeA, Ressource.OR));
        }

        @Test
        @DisplayName("Un tick très court produisant 0 ressource ne lève pas d'exception")
        void testTickTresCourtSansErreur() {
            BatimentProduction mine = BatimentFactory.creerBatimentProduction(
                    royaumeA, 13, "Petite mine", 2500, Ressource.OR, 10, 1
            );
            mine.getChantier().finaliser(mine.getChantier().getDateFinPrevue());

            // 10 OR/h pendant 5 secondes = 0.013 -> 0 OR
            moteur.executerTick(Duration.ofSeconds(5));

            assertEquals(0, getStock(royaumeA, Ressource.OR));
        }

        @Test
        @DisplayName("3600 petits ticks de 1 seconde créditent exactement la production horaire sans perte d'arrondi")
        void testProductionAccumuleeSurPetitsTicks() {
            BatimentProduction mine = BatimentFactory.creerBatimentProduction(
                    royaumeA, 14, "Mine précise", 2500, Ressource.OR, 100, 1
            );
            mine.getChantier().finaliser(mine.getChantier().getDateFinPrevue());

            for (int i = 0; i < 3600; i++) {
                moteur.executerTick(Duration.ofSeconds(1));
            }

            assertEquals(100, getStock(royaumeA, Ressource.OR));
        }

        @Test
        @DisplayName("4 bâtiments de ressources différentes sur un même royaume accumulent indépendamment sans interférence")
        void testMultiRessourcesAccumuleesIndependamment() {
            BatimentProduction mine = BatimentFactory.creerBatimentProduction(
                    royaumeA, 15, "Mine", 2500, Ressource.OR, 100, 1);
            BatimentProduction scierie = BatimentFactory.creerBatimentProduction(
                    royaumeA, 16, "Scierie", 2000, Ressource.BOIS, 30, 1);
            BatimentProduction carriere = BatimentFactory.creerBatimentProduction(
                    royaumeA, 17, "Carrière", 2000, Ressource.PIERRE, 75, 1);
            BatimentProduction taverne = BatimentFactory.creerBatimentProduction(
                    royaumeA, 18, "Taverne", 2000, Ressource.NOURRITURE, 120, 1);

            mine.getChantier().finaliser(mine.getChantier().getDateFinPrevue());
            scierie.getChantier().finaliser(scierie.getChantier().getDateFinPrevue());
            carriere.getChantier().finaliser(carriere.getChantier().getDateFinPrevue());
            taverne.getChantier().finaliser(taverne.getChantier().getDateFinPrevue());

            for (int i = 0; i < 60; i++) {
                moteur.executerTick(Duration.ofMinutes(1));
            }

            assertEquals(100, getStock(royaumeA, Ressource.OR));
            assertEquals(30, getStock(royaumeA, Ressource.BOIS));
            assertEquals(75, getStock(royaumeA, Ressource.PIERRE));
            assertEquals(120, getStock(royaumeA, Ressource.NOURRITURE));
        }

        @Test
        @DisplayName("Les accumulateurs de deux royaumes différents sont strictement indépendants")
        void testAccumulateursIndependantsEntreRoyaumes() {
            BatimentProduction mineA = BatimentFactory.creerBatimentProduction(
                    royaumeA, 19, "Mine A", 2500, Ressource.OR, 100, 1);
            BatimentProduction mineB = BatimentFactory.creerBatimentProduction(
                    royaumeB, 20, "Mine B", 2500, Ressource.OR, 50, 1);
            mineA.getChantier().finaliser(mineA.getChantier().getDateFinPrevue());
            mineB.getChantier().finaliser(mineB.getChantier().getDateFinPrevue());

            for (int i = 0; i < 60; i++) {
                moteur.executerTick(Duration.ofMinutes(1));
            }

            assertEquals(100, getStock(royaumeA, Ressource.OR));
            assertEquals(50, getStock(royaumeB, Ressource.OR));
        }

        @Test
        @DisplayName("Duration.ZERO ne crédite rien et ne corrompt pas les restes accumulés")
        void testTickZeroNeModifiePasAccumulateur() {
            BatimentProduction mine = BatimentFactory.creerBatimentProduction(
                    royaumeA, 25, "Mine", 2500, Ressource.OR, 100, 1);
            mine.getChantier().finaliser(mine.getChantier().getDateFinPrevue());

            moteur.executerTick(Duration.ofMinutes(30)); // +50 OR
            moteur.executerTick(Duration.ZERO);          // +0 OR
            moteur.executerTick(Duration.ofMinutes(30)); // +50 OR

            assertEquals(100, getStock(royaumeA, Ressource.OR));
        }
    }

    // =========================================================================
    // 3. Chantiers de construction
    // =========================================================================

    @Nested
    @DisplayName("Finalisation des chantiers de construction")
    class ChantiersTests {

        @Test
        @DisplayName("Un chantier s'achève automatiquement quand le temps dépasse sa dateFinPrevue")
        void testChantierSAcheveApresEcheance() {
            // Mine avec 1 ouvrier : tempsBase = 180s (3 minutes)
            BatimentProduction mine = BatimentFactory.creerBatimentProduction(
                    royaumeA, 20, "Mine d'or", 2500, Ressource.OR, 100, 1
            );
            ChantierConstruction chantier = mine.getChantier();
            horloge.initialiser(chantier.getDateDebut());

            moteur.executerTick(Duration.ofMinutes(4));

            assertFalse(mine.isEnConstruction());
            assertNull(mine.getChantier());
            assertTrue(mine.estOperationnel());
            assertEquals(100, royaumeA.getPopulationDisponible());
            assertEquals(0, royaumeA.getPopulationOuvriere());
        }

        @Test
        @DisplayName("Un chantier ne s'achève pas si l'avance de temps est inférieure au temps restant")
        void testChantierNeSAchevePasAvantEcheance() {
            // Mine avec 1 ouvrier : tempsBase = 180s (3 minutes)
            BatimentProduction mine = BatimentFactory.creerBatimentProduction(
                    royaumeA, 21, "Mine d'or", 2500, Ressource.OR, 100, 1
            );
            ChantierConstruction chantier = mine.getChantier();
            horloge.initialiser(chantier.getDateDebut());

            moteur.executerTick(Duration.ofMinutes(2));

            assertTrue(mine.isEnConstruction());
            assertNotNull(mine.getChantier());
            assertFalse(mine.estOperationnel());
            assertEquals(99, royaumeA.getPopulationDisponible());
            assertEquals(1, royaumeA.getPopulationOuvriere());
        }

        @Test
        @DisplayName("Une amélioration de niveau 1 à 2 achevée par le moteur double la production au tick suivant")
        void testAmeliorationBatimentPuisProductionDoublee() {
            // Débloquer le palier 2 du château et fournir les ressources pour améliorer la mine
            royaumeA.getChateau().ameliorer();
            royaumeA.crediterRessources(Ressource.BOIS, 500);
            royaumeA.crediterRessources(Ressource.PIERRE, 500);
            royaumeA.crediterRessources(Ressource.NOURRITURE, 500);
            royaumeA.crediterRessources(Ressource.OR, 500);

            BatimentProduction mine = BatimentFactory.creerBatimentProduction(
                    royaumeA, 22, "Mine d'or", 2500, Ressource.OR, 100, 1
            );
            mine.getChantier().finaliser(mine.getChantier().getDateFinPrevue());

            // Lancer l'amélioration vers le niveau 2 (180s avec 1 ouvrier)
            mine.ameliorer(1, royaumeA);
            int orApresLancement = getStock(royaumeA, Ressource.OR);
            horloge.initialiser(mine.getChantier().getDateDebut());

            // Tick 1 (4 min) : achève le chantier sans produire rétroactivement
            moteur.executerTick(Duration.ofMinutes(4));
            assertEquals(2, mine.getNiveau());
            assertTrue(mine.estOperationnel());
            assertEquals(orApresLancement, getStock(royaumeA, Ressource.OR));

            // Tick 2 (1h) : la mine niveau 2 produit 200 OR/h
            moteur.executerTick(Duration.ofHours(1));
            assertEquals(orApresLancement + 200, getStock(royaumeA, Ressource.OR));
        }
    }

    // =========================================================================
    // 4. Sessions d'entraînement militaire
    // =========================================================================

    @Nested
    @DisplayName("Finalisation des sessions d'entraînement")
    class EntrainementsTests {

        @Test
        @DisplayName("Une session d'entraînement achevée reverse les soldats dans la garnison")
        void testEntrainementTermineReverseDansGarnison() {
            // 2 archers coûtent 20 OR, 20 BOIS, 20 NOURRITURE et durent 10 minutes (5 min * 2)
            royaumeA.crediterRessources(Ressource.OR, 100);
            royaumeA.crediterRessources(Ressource.BOIS, 100);
            royaumeA.crediterRessources(Ressource.NOURRITURE, 100);

            boolean lance = royaumeA.entrainerTroupe(TypeTroupe.ARCHER, 2, horloge.getTempsCourant());
            assertTrue(lance);
            assertEquals(2, royaumeA.getPopulationEnEntrainement());
            assertEquals(0, royaumeA.getPopulationMilitaire());

            // À t+5 min : pas encore terminé
            moteur.executerTick(Duration.ofMinutes(5));
            assertEquals(2, royaumeA.getPopulationEnEntrainement());
            assertEquals(0, getEffectifGarnison(royaumeA, TypeTroupe.ARCHER));

            // À t+11 min : terminé -> bascule en garnison
            moteur.executerTick(Duration.ofMinutes(6));
            assertEquals(0, royaumeA.getPopulationEnEntrainement());
            assertEquals(2, royaumeA.getPopulationMilitaire());
            assertEquals(2, getEffectifGarnison(royaumeA, TypeTroupe.ARCHER));
        }
    }

    // =========================================================================
    // 5. Expéditions militaires (Attaques)
    // =========================================================================

    @Nested
    @DisplayName("Résolution et retour des attaques")
    class AttaquesTests {

        @Test
        @DisplayName("Une attaque passe de ALLER à RETOUR à dateImpact (pertes + butin), puis à TERMINEE à dateRetourPrevue")
        void testAttaqueCycleCompletAllerCombatRetour() {
            // Préparation attaquant : 20 cavaliers (vitesse 15 -> distance 15 = 1h aller, 1h retour)
            royaumeA.ajouterTroupes(TypeTroupe.CAVALIER, 20);
            royaumeA.setPopulationMilitaire(20);

            // Préparation défenseur : 5 archers + 200 OR à piller
            royaumeB.ajouterTroupes(TypeTroupe.ARCHER, 5);
            royaumeB.setPopulationMilitaire(5);
            royaumeB.crediterRessources(Ressource.OR, 200);

            Attaque attaque = royaumeA.lancerAttaque(
                    royaumeB, Map.of(TypeTroupe.CAVALIER, 20), 15.0, horloge.getTempsCourant()
            );
            moteur.addAttaque(attaque);

            // Avant dateImpact (t+30 min) : toujours en ALLER
            moteur.executerTick(Duration.ofMinutes(30));
            assertEquals(StatutAttaque.ALLER, attaque.getStatut());

            // À dateImpact (t+1h) : combat résolu, passage en RETOUR, butin pillé
            moteur.executerTick(Duration.ofMinutes(30));
            assertEquals(StatutAttaque.RETOUR, attaque.getStatut());
            assertTrue(attaque.isVictoireAttaquant());
            assertEquals(0, getStock(royaumeB, Ressource.OR));
            assertFalse(attaque.getButin().isEmpty());
            assertEquals(0, getEffectifGarnison(royaumeA, TypeTroupe.CAVALIER));

            // À dateRetourPrevue (t+2h) : troupes survivantes et butin restitués à l'attaquant
            moteur.executerTick(Duration.ofHours(1));
            assertEquals(StatutAttaque.TERMINEE, attaque.getStatut());
            assertTrue(getEffectifGarnison(royaumeA, TypeTroupe.CAVALIER) > 0);
            assertEquals(200, getStock(royaumeA, Ressource.OR));
        }

        @Test
        @DisplayName("Un tick unique dépassant aller et retour résout le combat et finalise le retour")
        void testAttaqueAllerEtRetourDansUnSeulTick() {
            royaumeA.ajouterTroupes(TypeTroupe.CAVALIER, 20);
            royaumeA.setPopulationMilitaire(20);
            royaumeB.crediterRessources(Ressource.BOIS, 150);

            Attaque attaque = royaumeA.lancerAttaque(
                    royaumeB, Map.of(TypeTroupe.CAVALIER, 20), 15.0, horloge.getTempsCourant()
            );
            moteur.addAttaque(attaque);

            // 1h aller + 1h retour = 2h -> un tick de 3h doit tout boucler
            moteur.executerTick(Duration.ofHours(3));

            assertEquals(StatutAttaque.TERMINEE, attaque.getStatut());
            assertEquals(20, getEffectifGarnison(royaumeA, TypeTroupe.CAVALIER));
            assertEquals(150, getStock(royaumeA, Ressource.BOIS));
        }

        @Test
        @DisplayName("Une attaque perdante passe directement de ALLER à TERMINEE à dateImpact")
        void testAttaquePerdanteTermineeSansRetour() {
            royaumeA.ajouterTroupes(TypeTroupe.ARCHER, 2);
            royaumeA.setPopulationMilitaire(2);

            royaumeB.ajouterTroupes(TypeTroupe.CAVALIER, 30);
            royaumeB.setPopulationMilitaire(30);

            // Archers vitesse 10 -> distance 10 = 1h aller
            Attaque attaque = royaumeA.lancerAttaque(
                    royaumeB, Map.of(TypeTroupe.ARCHER, 2), 10.0, horloge.getTempsCourant()
            );
            moteur.addAttaque(attaque);

            moteur.executerTick(Duration.ofHours(1));

            assertEquals(StatutAttaque.TERMINEE, attaque.getStatut());
            assertFalse(attaque.isVictoireAttaquant());
            assertEquals(0, getEffectifGarnison(royaumeA, TypeTroupe.ARCHER));
        }

        @Test
        @DisplayName("Une attaque déjà TERMINEE ne re-crédite ni troupes ni butin lors des ticks suivants")
        void testAttaqueTermineeIdempotenteSurTicksSuivants() {
            royaumeA.ajouterTroupes(TypeTroupe.CAVALIER, 20);
            royaumeA.setPopulationMilitaire(20);
            royaumeB.crediterRessources(Ressource.OR, 100);

            Attaque attaque = royaumeA.lancerAttaque(
                    royaumeB, Map.of(TypeTroupe.CAVALIER, 20), 15.0, horloge.getTempsCourant()
            );
            moteur.addAttaque(attaque);

            moteur.executerTick(Duration.ofHours(3));
            assertEquals(StatutAttaque.TERMINEE, attaque.getStatut());
            int orApresRetour = getStock(royaumeA, Ressource.OR);
            int cavaliersApresRetour = getEffectifGarnison(royaumeA, TypeTroupe.CAVALIER);

            // Un tick supplémentaire ne doit rien re-créditer
            moteur.executerTick(Duration.ofHours(2));
            assertEquals(StatutAttaque.TERMINEE, attaque.getStatut());
            assertEquals(orApresRetour, getStock(royaumeA, Ressource.OR));
            assertEquals(cavaliersApresRetour, getEffectifGarnison(royaumeA, TypeTroupe.CAVALIER));
        }
    }

    // =========================================================================
    // 6. Croissance de la population (Maisons) & Royaume en ruine
    // =========================================================================

    @Nested
    @DisplayName("Croissance de population (Maisons) et royaume en ruine")
    class CroissanceEtRuineTests {

        @Test
        @DisplayName("Une maison opérationnelle (niv 1 = +12%/h) augmente populationDisponible en 1h, rien sans maison")
        void testCroissancePopulationUneHeureAvecMaison() {
            Maison maison = BatimentFactory.creerMaison(royaumeA, 30, "Maison 1", 1);
            maison.getChantier().finaliser(maison.getChantier().getDateFinPrevue());

            moteur.executerTick(Duration.ofHours(1));

            assertEquals(112, royaumeA.getPopulationDisponible());
            assertEquals(100, royaumeB.getPopulationDisponible());
        }

        @Test
        @DisplayName("Sur 30 minutes, une maison niv 1 (+12%/h) ajoute +6% à populationDisponible")
        void testCroissancePopulationDemiHeure() {
            Maison maison = BatimentFactory.creerMaison(royaumeA, 31, "Maison 1", 1);
            maison.getChantier().finaliser(maison.getChantier().getDateFinPrevue());

            moteur.executerTick(Duration.ofMinutes(30));

            assertEquals(106, royaumeA.getPopulationDisponible());
        }

        @Test
        @DisplayName("Une maison achevée pendant un tick ne fait grandir la population qu'au tick suivant")
        void testMaisonAcheveePendantTickNeProduitQuAuTickSuivant() {
            // Maison avec 1 ouvrier : 120s (2 minutes)
            Maison maison = BatimentFactory.creerMaison(royaumeA, 32, "Maison neuve", 1);
            horloge.initialiser(maison.getChantier().getDateDebut());

            // Tick 1 (3 min) : achève la construction, libère l'ouvrier (100 pop), pas de croissance rétroactive
            moteur.executerTick(Duration.ofMinutes(3));
            assertTrue(maison.estOperationnel());
            assertEquals(100, royaumeA.getPopulationDisponible());

            // Tick 2 (1h) : la maison opérationnelle génère +12%
            moteur.executerTick(Duration.ofHours(1));
            assertEquals(112, royaumeA.getPopulationDisponible());
        }

        @Test
        @DisplayName("Un royaume en ruine ne produit plus de ressources ni de population, mais conserve ses stocks")
        void testRoyaumeEnRuineBloqueProductionEtCroissance() {
            BatimentProduction mine = BatimentFactory.creerBatimentProduction(
                    royaumeA, 33, "Mine d'or", 2500, Ressource.OR, 100, 1
            );
            mine.getChantier().finaliser(mine.getChantier().getDateFinPrevue());

            Maison maison = BatimentFactory.creerMaison(royaumeA, 34, "Maison", 1);
            maison.getChantier().finaliser(maison.getChantier().getDateFinPrevue());

            royaumeA.crediterRessources(Ressource.OR, 50);
            royaumeA.setEnRuine(true);

            moteur.executerTick(Duration.ofHours(1));

            assertEquals(50, getStock(royaumeA, Ressource.OR));
            assertEquals(100, royaumeA.getPopulationDisponible());
        }

        @Test
        @DisplayName("60 petits ticks de 1 minute avec une maison accumulent les fractions et font grandir la population")
        void testCroissancePopulationAccumuleeSurPetitsTicks() {
            Maison maison = BatimentFactory.creerMaison(royaumeA, 35, "Maison précise", 1);
            maison.getChantier().finaliser(maison.getChantier().getDateFinPrevue());

            for (int i = 0; i < 60; i++) {
                moteur.executerTick(Duration.ofMinutes(1));
            }

            assertTrue(royaumeA.getPopulationDisponible() >= 112);
        }

        @Test
        @DisplayName("Si une maison est détruite en cours d'accumulation, la population cesse immédiatement de grandir")
        void testDestructionMaisonStoppeCroissanceMemeAvecReste() {
            Maison maison = BatimentFactory.creerMaison(royaumeA, 36, "Maison fragile", 1);
            maison.getChantier().finaliser(maison.getChantier().getDateFinPrevue());

            // 2 minutes accumulent 0.4 habitant dans le reste (0 crédité)
            moteur.executerTick(Duration.ofMinutes(2));
            assertEquals(100, royaumeA.getPopulationDisponible());

            // Destruction de la maison -> bonusCroissance revient à 0
            royaumeA.recevoirDegats(maison, 200);
            assertEquals(0.0, royaumeA.getBonusCroissance(), 1e-9);

            // 2 heures plus tard : aucune croissance ne doit se produire
            moteur.executerTick(Duration.ofHours(2));
            assertEquals(100, royaumeA.getPopulationDisponible());
        }

        @Test
        @DisplayName("Si populationDisponible vaut 0 malgré une maison opérationnelle, aucune erreur et reste à 0")
        void testCroissanceAvecPopulationDisponibleZero() {
            Maison maison = BatimentFactory.creerMaison(royaumeA, 37, "Maison vide", 1);
            maison.getChantier().finaliser(maison.getChantier().getDateFinPrevue());
            royaumeA.setPopulationDisponible(0);

            moteur.executerTick(Duration.ofHours(2));

            assertEquals(0, royaumeA.getPopulationDisponible());
        }

        @Test
        @DisplayName("Un royaume qui passe en ruine arrête de produire mais ses stocks déjà accumulés restent pillables")
        void testRoyaumeEnRuineRestePillableParAttaque() {
            BatimentProduction mine = BatimentFactory.creerBatimentProduction(
                    royaumeB, 38, "Mine B", 2500, Ressource.OR, 100, 1);
            mine.getChantier().finaliser(mine.getChantier().getDateFinPrevue());

            // 30 min avant ruine -> royaumeB accumule 50 OR
            moteur.executerTick(Duration.ofMinutes(30));
            assertEquals(50, getStock(royaumeB, Ressource.OR));

            // royaumeB passe en ruine, royaumeA l'attaque avec 10 cavaliers (distance 15 = 1h aller, 1h retour)
            royaumeB.setEnRuine(true);
            royaumeA.ajouterTroupes(TypeTroupe.CAVALIER, 10);
            royaumeA.setPopulationMilitaire(10);
            Attaque pillage = royaumeA.lancerAttaque(
                    royaumeB, Map.of(TypeTroupe.CAVALIER, 10), 15.0, horloge.getTempsCourant()
            );
            moteur.addAttaque(pillage);

            // 2h plus tard : royaumeB n'a rien produit de plus, et royaumeA a pillé exactement les 50 OR
            moteur.executerTick(Duration.ofHours(2));
            assertEquals(StatutAttaque.TERMINEE, pillage.getStatut());
            assertEquals(0, getStock(royaumeB, Ressource.OR));
            assertEquals(50, getStock(royaumeA, Ressource.OR));
        }

        @Test
        @DisplayName("La croissance reste linéaire et active même quand toute la population disponible est en chantier")
        void testCroissancePopulationResteLineaireMemeSiTousOuvriersTravaillent() {
            Maison maison = BatimentFactory.creerMaison(royaumeA, 39, "Maison ouvrière", 1);
            maison.getChantier().finaliser(maison.getChantier().getDateFinPrevue());
            royaumeA.affecterOuvriers(100);
            assertEquals(0, royaumeA.getPopulationDisponible());
            assertEquals(100, royaumeA.getPopulationOuvriere());

            moteur.executerTick(Duration.ofHours(1));

            assertEquals(12, royaumeA.getPopulationDisponible());
        }

        @Test
        @DisplayName("La croissance de population est plafonnée sans overflow int sur de longs ticks")
        void testCroissancePopulationPlafonneeSansOverflow() {
            Maison maison = BatimentFactory.creerMaison(royaumeA, 40, "Maison géante", 1);
            maison.getChantier().finaliser(maison.getChantier().getDateFinPrevue());
            royaumeA.setPopulationDisponible(MoteurJeu.POPULATION_TOTALE_MAX - 5);

            moteur.executerTick(Duration.ofDays(365));

            assertEquals(MoteurJeu.POPULATION_TOTALE_MAX, royaumeA.getPopulationDisponible());
        }

        @Test
        @DisplayName("La production de ressources est plafonnée à Integer.MAX_VALUE sans ArithmeticException")
        void testProductionRessourcesPlafonneeSansOverflow() {
            BatimentProduction mine = BatimentFactory.creerBatimentProduction(
                    royaumeA, 41, "Mine infinie", 500, Ressource.OR, 1000, 1);
            mine.getChantier().finaliser(mine.getChantier().getDateFinPrevue());
            royaumeA.crediterRessources(Ressource.OR, Integer.MAX_VALUE - 50);

            moteur.executerTick(Duration.ofHours(1));

            assertEquals(Integer.MAX_VALUE, getStock(royaumeA, Ressource.OR));
        }
    }
}

package royaume.dao;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import royaume.model.Partie;
import royaume.model.StatutPartie;

public interface IDAOPartie extends JpaRepository<Partie, Integer> {

    List<Partie> findByStatut(StatutPartie statut);

    @Query("SELECT p FROM Partie p JOIN p.royaumes r WHERE r.id = :royaumeId")
    Optional<Partie> findFirstByRoyaumeId(@Param("royaumeId") Integer royaumeId);

    @Query("SELECT p FROM Partie p JOIN p.royaumes r WHERE r.id = :royaumeId AND p.statut = :statut")
    Optional<Partie> findByRoyaumeIdAndStatut(@Param("royaumeId") Integer royaumeId, @Param("statut") StatutPartie statut);

    @Query("SELECT r.id FROM Partie p JOIN p.royaumes r WHERE p.id = :partieId ORDER BY r.id ASC")
    List<Integer> findRoyaumeIdsByPartieId(@Param("partieId") Integer partieId);
}

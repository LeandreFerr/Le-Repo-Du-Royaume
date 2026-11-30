package royaume.dao;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import royaume.model.Royaume;
import royaume.model.militaire.SessionEntrainement;

public interface IDAOSessionEntrainement extends JpaRepository<SessionEntrainement, Integer> {

    /** Sessions non finalisées (finalisee = false) d'un royaume. */
    List<SessionEntrainement> findByRoyaumeAndFinaliseeFalse(Royaume royaume);

    List<SessionEntrainement> findByRoyaumeAndFinalisee(Royaume royaume, boolean finalisee);

    boolean existsByRoyaumeIdAndFinaliseeFalseAndDateFinPrevueLessThanEqual(Integer royaumeId, LocalDateTime date);

    @Query("SELECT DISTINCT s.royaume.id FROM SessionEntrainement s WHERE s.finalisee = false AND s.dateFinPrevue <= :date")
    List<Integer> findRoyaumeIdsAvecSessionsEchues(@Param("date") LocalDateTime date);

}
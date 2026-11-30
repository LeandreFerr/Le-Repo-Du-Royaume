package royaume.dao;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import royaume.model.batiment.ChantierConstruction;

public interface IDAOChantierConstruction extends JpaRepository<ChantierConstruction, Integer> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ChantierConstruction c WHERE c.id = :id")
    Optional<ChantierConstruction> findByIdForUpdate(@Param("id") Integer id);

    @Query("SELECT c.royaume.id FROM ChantierConstruction c WHERE c.id = :id")
    Optional<Integer> findRoyaumeIdById(@Param("id") Integer id);

    List<ChantierConstruction> findByDateFinPrevueLessThanEqual(
        LocalDateTime date
    );

    Optional<ChantierConstruction> findByBatiment_Id(Integer batimentId);

    List<ChantierConstruction> findByRoyaume_Id(Integer royaumeId);
}

   //save(ChantierConstruction chantier);

   // findById(Integer id);

   // findAll();

 // deleteById(Integer id);

// delete(ChantierConstruction chantier);

//  existsById(Integer id);

package royaume.dao;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import royaume.model.Royaume;

public interface IDAORoyaume extends JpaRepository<Royaume, Integer> {

    boolean existsByNom(String nom);
    @Query("SELECT r FROM Royaume r LEFT JOIN FETCH r.peuple WHERE r.nom = :nom")
    List<Royaume> findByNom(@Param("nom") String nom);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Royaume r WHERE r.id = :id")
    Optional<Royaume> findByIdForUpdate(@Param("id") Integer id);

}
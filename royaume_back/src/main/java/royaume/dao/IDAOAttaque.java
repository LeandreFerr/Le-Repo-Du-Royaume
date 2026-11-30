package royaume.dao;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import royaume.model.Royaume;
import royaume.model.militaire.Attaque;
import royaume.model.militaire.StatutAttaque;

public interface IDAOAttaque extends JpaRepository<Attaque, Integer> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Attaque a WHERE a.id = :id")
    Optional<Attaque> findByIdForUpdate(@Param("id") Integer id);

    @Query("SELECT a.attaquant.id FROM Attaque a WHERE a.id = :id")
    Optional<Integer> findAttaquantIdById(@Param("id") Integer id);

    @Query("SELECT a.defenseur.id FROM Attaque a WHERE a.id = :id")
    Optional<Integer> findDefenseurIdById(@Param("id") Integer id);

    List<Attaque> findByStatut(StatutAttaque statut);

    /** Ex : attaques en cours = ALLER + RETOUR. */
    List<Attaque> findByStatutIn(Collection<StatutAttaque> statuts);

    List<Attaque> findByAttaquant(Royaume attaquant);

    List<Attaque> findByDefenseur(Royaume defenseur);
}
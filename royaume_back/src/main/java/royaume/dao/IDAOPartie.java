package royaume.dao;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import royaume.model.Partie;
import royaume.model.StatutPartie;

public interface IDAOPartie extends JpaRepository<Partie, Integer> {

    List<Partie> findByStatut(StatutPartie statut);
}

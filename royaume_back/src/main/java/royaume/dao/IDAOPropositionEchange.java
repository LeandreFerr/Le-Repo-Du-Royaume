package royaume.dao;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import royaume.model.PropositionEchange;
import royaume.model.Royaume;
import royaume.model.StatutEchange;

public interface IDAOPropositionEchange extends JpaRepository<PropositionEchange, Integer> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT p FROM PropositionEchange p WHERE p.id = :id")
	Optional<PropositionEchange> findByIdForUpdate(@Param("id") Integer id);

	@Query("SELECT p.expediteur.id FROM PropositionEchange p WHERE p.id = :id")
	Optional<Integer> findExpediteurIdById(@Param("id") Integer id);

	@Query("SELECT p.destinataire.id FROM PropositionEchange p WHERE p.id = :id")
	Optional<Integer> findDestinataireIdById(@Param("id") Integer id);

	List<PropositionEchange> findByDestinataireAndStatut(Royaume destinataire, StatutEchange statut);
List<PropositionEchange> findByStatut(StatutEchange statut);

    List<PropositionEchange> findByDestinataireId(Integer destinataireId);

    List<PropositionEchange> findByExpediteurId(Integer expediteurId);
}

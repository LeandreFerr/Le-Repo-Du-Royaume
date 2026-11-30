package royaume.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import royaume.dao.IDAOUtilisateur;
import royaume.model.Utilisateur;

@Component
public class AutorisationService {

    private final IDAOUtilisateur utilisateurDAO;

    public AutorisationService(IDAOUtilisateur utilisateurDAO) {
        this.utilisateurDAO = utilisateurDAO;
    }

    public void verifierProprietaireUtilisateur(Integer utilisateurId, Authentication authentication) {
        if (authentication == null) {
            return;
        }
        if (estAdmin(authentication)) {
            return;
        }
        if (utilisateurId == null || !utilisateurId.toString().equals(authentication.getName())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Action interdite.");
        }
    }

    @Transactional(readOnly = true)
    public void verifierProprietaireRoyaume(Integer royaumeId, Authentication authentication) {
        if (authentication == null) {
            return;
        }
        if (estAdmin(authentication)) {
            return;
        }
        Integer userId = extraireUtilisateurId(authentication);
        Utilisateur utilisateur = utilisateurDAO.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Utilisateur introuvable."));

        if (utilisateur.getRoyaume() == null || !royaumeId.equals(utilisateur.getRoyaume().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Action interdite sur ce royaume.");
        }
    }

    @Transactional(readOnly = true)
    public void verifierProprietaireDestinataireMessage(Integer destinataireOuRoyaumeId, Authentication authentication) {
        if (authentication == null) {
            return;
        }
        if (estAdmin(authentication)) {
            return;
        }
        Integer userId = extraireUtilisateurId(authentication);
        if (userId.equals(destinataireOuRoyaumeId)) {
            return;
        }
        Utilisateur utilisateur = utilisateurDAO.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Utilisateur introuvable."));

        if (utilisateur.getRoyaume() == null || !destinataireOuRoyaumeId.equals(utilisateur.getRoyaume().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès interdit aux messages d'un autre joueur.");
        }
    }

    private boolean estAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
            .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    private Integer extraireUtilisateurId(Authentication authentication) {
        try {
            return Integer.valueOf(authentication.getName());
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Identité de jeton invalide.");
        }
    }
}

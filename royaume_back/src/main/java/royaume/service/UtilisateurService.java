package royaume.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import royaume.dao.IDAOUtilisateur;
import royaume.dto.request.AuthRequest;
import royaume.dto.request.InscriptionRequest;
import royaume.dto.response.AuthResponse;
import royaume.dto.response.UtilisateurResponse;
import royaume.model.Royaume;
import royaume.model.Utilisateur;
import royaume.service.JwtService;;

@Service
@Transactional(readOnly = true)
public class UtilisateurService {

    private final IDAOUtilisateur utilisateurDAO;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public UtilisateurService(IDAOUtilisateur utilisateurDAO,
                              PasswordEncoder passwordEncoder,
                              JwtService jwtService) {
        this.utilisateurDAO = utilisateurDAO;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse authentifier(AuthRequest request) {

        Utilisateur utilisateur = utilisateurDAO.findByPseudo(request.pseudo())
                .or(() -> utilisateurDAO.findByEmail(request.pseudo()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Identifiants incorrects"));

        if (!passwordEncoder.matches(request.password(), utilisateur.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants incorrects");
        }

        utilisateur.setOnline(true);
        utilisateurDAO.save(utilisateur);

        return new AuthResponse(jwtService.generer(utilisateur), convertirEnResponse(utilisateur));
    }

    @Transactional
    public UtilisateurResponse inscrire(InscriptionRequest request) {

        if (utilisateurDAO.existsByPseudo(request.pseudo())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ce pseudo est déjà utilisé.");
        }
        if (utilisateurDAO.existsByEmail(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé.");
        }

        Utilisateur utilisateur = new Utilisateur(
                null, request.pseudo(), request.email(),
                passwordEncoder.encode(request.password()), false, false, null);

        return convertirEnResponse(utilisateurDAO.save(utilisateur));
    }

    @Transactional
    public void logout(Integer id) {
        Utilisateur utilisateur = trouverEntite(id);
        utilisateur.seDeconnecter();
        utilisateurDAO.save(utilisateur);
    }

    public UtilisateurResponse getUtilisateurById(Integer id) {
        return convertirEnResponse(trouverEntite(id));
    }

    private Utilisateur trouverEntite(Integer id) {
        return utilisateurDAO.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "L'utilisateur " + id + " n'existe pas."));
    }

    private UtilisateurResponse convertirEnResponse(Utilisateur u) {
        Royaume royaume = u.getRoyaume();
        return new UtilisateurResponse(
                u.getId(), u.getPseudo(), u.getEmail(), u.isOnline(), u.isAdmin(),
                royaume != null ? royaume.getId() : null,
                royaume != null ? royaume.getNom() : null);
    }
}
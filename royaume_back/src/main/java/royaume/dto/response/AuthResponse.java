package royaume.dto.response;

public record AuthResponse(
    String token,
    UtilisateurResponse utilisateur
) {}
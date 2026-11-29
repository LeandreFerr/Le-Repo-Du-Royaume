package royaume.dto.response;

public record ClassementJoueurResponse(
    String pseudoJoueur,
    String nomRoyaume,
    int niveau,
    int population,
    int or,
    Integer position
) {}
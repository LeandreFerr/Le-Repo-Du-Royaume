package royaume.model.militaire;

import java.util.Objects;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class ContingentTroupe {

    @NotNull
    private TypeTroupe type;

    @Min(0)
    private int quantite;

    /** Requis par JPA et Jackson (désérialisation du JSON). */
    public ContingentTroupe() {}

    public ContingentTroupe(TypeTroupe type, int quantite) {
        this.type = type;
        this.quantite = quantite;   // la validation (>= 0) est faite par Bean Validation
    }

    public void ajouter(int qte) {
        if (qte < 0) throw new IllegalArgumentException("Quantité négative");
        quantite = (int) Math.min(Integer.MAX_VALUE, (long) quantite + qte);
    }

    public void retirer(int qte) {
        if (qte < 0) throw new IllegalArgumentException("Quantité négative");
        if (qte > quantite) throw new IllegalArgumentException("Stock insuffisant : " + quantite);
        quantite -= qte;
    }

    public TypeTroupe getType() { return type; }
    public int getQuantite() { return quantite; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ContingentTroupe that)) return false;
        return quantite == that.quantite && type == that.type;
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, quantite);
    }
}
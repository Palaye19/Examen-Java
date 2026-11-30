package sn.isep.tprest.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Inscription publique : {name, email, password}.
 * Aucun champ role : sa présence est refusée en 400 (champ inconnu), le serveur attribue USER.
 */
@Schema(name = "RegisterRequest", description = "Inscription publique. Le champ role est interdit : le serveur attribue USER.")
public record RegisterRequest(
        @Schema(description = "Nom, 2 à 100 caractères après suppression des espaces aux extrémités",
                example = "Awa Diop", requiredMode = Schema.RequiredMode.REQUIRED)
        String name,

        @Schema(description = "Email valide, 254 caractères au plus, normalisé en minuscules",
                example = "awa.diop@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
        String email,

        @Schema(description = "8 à 72 caractères, conservé tel quel (espaces compris)",
                example = "MotDePasse-Exemple-1", format = "password", minLength = 8, maxLength = 72,
                requiredMode = Schema.RequiredMode.REQUIRED)
        String password) {

    @Override
    public String toString() {
        return "RegisterRequest[name=" + name + ", email=" + email + ", password=***]";
    }
}

package sn.isep.tprest.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "LoginRequest", description = "Connexion par email et mot de passe")
public record LoginRequest(
        @Schema(example = "awa.diop@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
        String email,

        @Schema(example = "MotDePasse-Exemple-1", format = "password", requiredMode = Schema.RequiredMode.REQUIRED)
        String password) {

    @Override
    public String toString() {
        return "LoginRequest[email=" + email + ", password=***]";
    }
}

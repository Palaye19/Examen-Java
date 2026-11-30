package sn.isep.tprest.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "TokenResponse", description = "JWT émis après une connexion réussie")
public record TokenResponse(
        @Schema(description = "JWT signé HS256 à coller dans Authorize (sans préfixe Bearer)",
                example = "eyJhbGciOiJIUzI1NiJ9.exemple.signature")
        String accessToken,

        @Schema(example = "Bearer")
        String tokenType,

        @Schema(description = "Durée de validité en secondes", example = "900")
        long expiresIn) {

    @Override
    public String toString() {
        return "TokenResponse[accessToken=***, tokenType=" + tokenType + ", expiresIn=" + expiresIn + "]";
    }
}

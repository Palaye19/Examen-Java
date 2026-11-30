package sn.isep.tprest.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Métadonnées OpenAPI et schéma de sécurité bearerAuth.
 * Le schéma est associé aux contrôleurs protégés (@SecurityRequirement) ;
 * l'inscription et la connexion sont déclarées explicitement publiques.
 */
@Configuration
@OpenAPIDefinition(info = @Info(
        title = "TP API REST sécurisée - Produits et utilisateurs",
        version = "1.0.0",
        description = """
                API JSON de gestion des produits et des utilisateurs (Spring Boot, MySQL, JWT).

                **Parcours** : 1) s'inscrire ou se connecter via *Authentification* ; \
                2) copier `accessToken` ; 3) cliquer sur **Authorize** et coller le token seul \
                (sans guillemets ni préfixe Bearer, Swagger l'ajoute).

                Rôles : `USER` consulte les produits ; `ADMIN` gère les produits et les utilisateurs.
                Toutes les erreurs suivent le format `{status, message, errors?, timestamp, path}`."""))
@SecurityScheme(
        name = OpenApiConfig.BEARER_AUTH,
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Collez uniquement la valeur de accessToken renvoyée par /api/auth/login.")
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";
}

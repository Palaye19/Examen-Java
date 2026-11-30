package sn.isep.tprest.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Réglages JWT lus depuis l'environnement (JWT_SECRET_BASE64, JWT_TTL_SECONDS).
 * La validation (taille de la clé, durée positive) est faite dans JwtService.
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secretBase64, long ttlSeconds) {

    @Override
    public String toString() {
        // Ne jamais exposer la clé dans un journal.
        return "JwtProperties[secretBase64=***, ttlSeconds=" + ttlSeconds + "]";
    }
}

package sn.isep.tprest.security;

import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Optional;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import org.springframework.stereotype.Service;
import sn.isep.tprest.config.JwtProperties;
import sn.isep.tprest.entity.User;

/**
 * Émission et vérification des JWT signés en HS256.
 * <ul>
 *   <li>Clé : JWT_SECRET_BASE64, au moins 32 octets après décodage, sinon l'application ne démarre pas.</li>
 *   <li>Contenu : sub = identifiant stable de l'utilisateur, iat, exp. Aucun mot de passe ni hachage.</li>
 *   <li>Vérification : signature, algorithme attendu (HS256 uniquement) et expiration.
 *       Les tokens non signés, modifiés ou mal formés sont refusés.</li>
 * </ul>
 * Les tokens ne sont jamais journalisés.
 */
@Service
public class JwtService {

    public static final String EXPECTED_ALGORITHM = "HS256";
    public static final int MIN_KEY_BYTES = 32;

    private final SecretKey key;
    private final long ttlSeconds;
    private final Clock clock;
    private final JwtParser parser;

    public JwtService(JwtProperties properties, Clock clock) {
        this.key = decodeKey(properties.secretBase64());
        if (properties.ttlSeconds() <= 0) {
            throw new IllegalStateException("JWT_TTL_SECONDS doit être un entier strictement positif");
        }
        this.ttlSeconds = properties.ttlSeconds();
        this.clock = clock;
        this.parser = Jwts.parser()
                .verifyWith(key)
                .clock(() -> Date.from(clock.instant()))
                .build();
    }

    /** Décode et contrôle la clé ; refuse une clé absente, non Base64 ou trop courte. */
    static SecretKey decodeKey(String base64) {
        if (base64 == null || base64.isBlank()) {
            throw new IllegalStateException("JWT_SECRET_BASE64 est manquant");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64.strip());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("JWT_SECRET_BASE64 n'est pas une valeur Base64 valide");
        }
        if (bytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("JWT_SECRET_BASE64 doit contenir au moins " + MIN_KEY_BYTES
                    + " octets aléatoires après décodage (" + bytes.length + " trouvés). "
                    + "Générez-la avec : openssl rand -base64 32");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    public String generateToken(User user) {
        Instant now = clock.instant();
        return Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttlSeconds)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * Retourne l'identifiant de l'utilisateur si le token est valide ; vide sinon
     * (signature incorrecte, token non signé, algorithme inattendu, expiré, mal formé).
     */
    public Optional<Long> parseUserId(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Jws<Claims> jws = parser.parseSignedClaims(token);
            if (!EXPECTED_ALGORITHM.equals(jws.getHeader().getAlgorithm())) {
                return Optional.empty();
            }
            Claims claims = jws.getPayload();
            if (claims.getSubject() == null || claims.getIssuedAt() == null || claims.getExpiration() == null) {
                return Optional.empty();
            }
            return Optional.of(Long.parseLong(claims.getSubject()));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public long getTtlSeconds() {
        return ttlSeconds;
    }
}

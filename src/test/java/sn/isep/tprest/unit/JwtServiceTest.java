package sn.isep.tprest.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;

import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sn.isep.tprest.config.JwtProperties;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.security.JwtService;

/** Tests unitaires du JWT : émission, signature, algorithme, expiration, taille de clé. */
class JwtServiceTest {

    private String keyBase64;
    private User user;

    @BeforeEach
    void setUp() throws Exception {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        keyBase64 = Base64.getEncoder().encodeToString(key);
        user = new User("Awa Diop", "awa@example.com", "hash-non-utilise", Role.USER);
        Field id = User.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(user, 42L);
    }

    private JwtService service(Clock clock, long ttl) {
        return new JwtService(new JwtProperties(keyBase64, ttl), clock);
    }

    @Test
    void validTokenContainsUserIdAndNoSecret() {
        JwtService jwt = service(Clock.systemUTC(), 900);
        String token = jwt.generateToken(user);

        assertThat(jwt.parseUserId(token)).contains(42L);
        String header = new String(Base64.getUrlDecoder().decode(token.split("\\.")[0]), StandardCharsets.UTF_8);
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        assertThat(header).contains("\"alg\":\"HS256\"");
        assertThat(payload).contains("\"sub\":\"42\"").contains("\"iat\"").contains("\"exp\"")
                .doesNotContain("password").doesNotContain("hash");
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtService jwt = service(Clock.systemUTC(), 900);
        String[] parts = jwt.generateToken(user).split("\\.");
        String forgedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"1\",\"iat\":1,\"exp\":9999999999}".getBytes(StandardCharsets.UTF_8));
        assertThat(jwt.parseUserId(parts[0] + "." + forgedPayload + "." + parts[2])).isEmpty();
    }

    @Test
    void unsignedTokenIsRejected() {
        JwtService jwt = service(Clock.systemUTC(), 900);
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"42\",\"iat\":1,\"exp\":9999999999}".getBytes(StandardCharsets.UTF_8));
        assertThat(jwt.parseUserId(header + "." + payload + ".")).isEmpty();
    }

    @Test
    void malformedTokenIsRejected() {
        JwtService jwt = service(Clock.systemUTC(), 900);
        assertThat(jwt.parseUserId("pas-un-jwt")).isEmpty();
        assertThat(jwt.parseUserId("")).isEmpty();
        assertThat(jwt.parseUserId(null)).isEmpty();
    }

    @Test
    void tokenSignedWithAnotherAlgorithmIsRejected() {
        byte[] longKey = new byte[64];
        new SecureRandom().nextBytes(longKey);
        keyBase64 = Base64.getEncoder().encodeToString(longKey);
        JwtService jwt = service(Clock.systemUTC(), 900);
        String hs512 = Jwts.builder().subject("42").issuedAt(new java.util.Date())
                .expiration(new java.util.Date(System.currentTimeMillis() + 60_000))
                // même clé, mais algorithme HS512 au lieu de HS256 attendu
                .signWith(new javax.crypto.spec.SecretKeySpec(longKey, "HmacSHA512"), Jwts.SIG.HS512).compact();
        assertThat(jwt.parseUserId(hs512)).isEmpty();
    }

    @Test
    void expiredTokenIsRejected() {
        Instant past = Instant.now().minus(Duration.ofHours(1));
        JwtService issuedInThePast = service(Clock.fixed(past, ZoneOffset.UTC), 60);
        String token = issuedInThePast.generateToken(user);

        JwtService now = service(Clock.systemUTC(), 60);
        assertThat(now.parseUserId(token)).isEmpty();
        // Le même token reste valide pendant sa durée de vie (horloge contrôlée)
        JwtService during = service(Clock.fixed(past.plusSeconds(30), ZoneOffset.UTC), 60);
        assertThat(during.parseUserId(token)).contains(42L);
    }

    @Test
    void keyMustBeAtLeast32RandomBytes() {
        assertThatThrownBy(() -> new JwtService(new JwtProperties(null, 900), Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class);
        // 32 caractères choisis à la main : seulement 24 octets après décodage Base64
        String handMade = "abcdefghijklmnopqrstuvwxyz012345";
        assertThatThrownBy(() -> new JwtService(new JwtProperties(handMade, 900), Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("32 octets");
        assertThatThrownBy(() -> new JwtService(new JwtProperties("une phrase !", 900), Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtService(new JwtProperties(keyBase64, 0), Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class);
    }
}

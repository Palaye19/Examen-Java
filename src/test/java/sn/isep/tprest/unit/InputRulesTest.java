package sn.isep.tprest.unit;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import sn.isep.tprest.validation.FieldErrors;
import sn.isep.tprest.validation.InputRules;

/** Tests unitaires ciblés des règles de l'étape IV (sans Spring ni base). */
class InputRulesTest {

    static final String EMAIL_254 = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "."
            + "d".repeat(57) + ".com";
    static final String EMAIL_255 = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "."
            + "d".repeat(58) + ".com";

    private static FieldErrors name(String raw) {
        FieldErrors e = new FieldErrors();
        InputRules.checkName(e, "name", InputRules.normalizeName(raw));
        return e;
    }

    private static FieldErrors email(String raw) {
        FieldErrors e = new FieldErrors();
        InputRules.checkEmail(e, InputRules.normalizeEmail(raw));
        return e;
    }

    private static FieldErrors password(String raw) {
        FieldErrors e = new FieldErrors();
        InputRules.checkPassword(e, raw, "obligatoire");
        return e;
    }

    private static FieldErrors price(String raw) {
        FieldErrors e = new FieldErrors();
        InputRules.checkPrice(e, raw == null ? null : new BigDecimal(raw));
        return e;
    }

    @Test
    @DisplayName("Nom : espaces aux extrémités retirés avant le contrôle de longueur")
    void nameIsStrippedBeforeLengthCheck() {
        assertThat(InputRules.normalizeName("  Clavier  ")).isEqualTo("Clavier");
        assertThat(name("Ab").isEmpty()).isTrue();
        assertThat(name("N".repeat(100)).isEmpty()).isTrue();
        assertThat(name("   " + "N".repeat(100) + "   ").isEmpty()).isTrue();
        assertThat(name("N".repeat(101)).has("name")).isTrue();
        assertThat(name("A").has("name")).isTrue();
        assertThat(name("   A   ").has("name")).isTrue();
        assertThat(name("    ").has("name")).isTrue();
        assertThat(name("").has("name")).isTrue();
        assertThat(name(null).has("name")).isTrue();
    }

    @Test
    @DisplayName("Email : normalisé (trim + minuscules Locale.ROOT), 254 caractères au plus")
    void emailRules() {
        assertThat(InputRules.normalizeEmail("  Awa.DIOP@Example.COM ")).isEqualTo("awa.diop@example.com");
        assertThat(EMAIL_254).hasSize(254);
        assertThat(EMAIL_255).hasSize(255);
        assertThat(email(EMAIL_254).isEmpty()).isTrue();
        assertThat(email(EMAIL_255).has("email")).isTrue();
        assertThat(email(null).has("email")).isTrue();
        assertThat(email("   ").has("email")).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"sans-arobase.example.com", "a@b", "@example.com", "a@@example.com",
            "a@example..com", "a b@example.com", "a@-example.com", "a@example.123", ".a@example.com"})
    void invalidEmailFormats(String raw) {
        assertThat(email(raw).has("email")).isTrue();
    }

    @Test
    @DisplayName("Mot de passe : 8 et 72 acceptés, 7 et 73 refusés, contenu jamais modifié")
    void passwordLimits() {
        assertThat(password("x".repeat(8)).isEmpty()).isTrue();
        assertThat(password("x".repeat(72)).isEmpty()).isTrue();
        assertThat(password("  avec des espaces  ").isEmpty()).isTrue();
        assertThat(password("x".repeat(7)).has("password")).isTrue();
        assertThat(password("x".repeat(73)).has("password")).isTrue();
        assertThat(password(null).has("password")).isTrue();
        // 8 caractères Unicode (emoji = 2 unités UTF-16 chacun) : la longueur est comptée en caractères
        assertThat(password("😀😀😀😀😀😀😀😀").isEmpty()).isTrue();
        // 40 caractères accentués = 80 octets : refusé à cause de la limite BCrypt
        assertThat(password("é".repeat(40)).has("password")).isTrue();
    }

    @Test
    @DisplayName("Prix : 0.01, 1, 12.34 acceptés ; 0, négatif, 1.234 et 1.230 refusés sans arrondi")
    void priceRules() {
        assertThat(price("0.01").isEmpty()).isTrue();
        assertThat(price("1").isEmpty()).isTrue();
        assertThat(price("12.34").isEmpty()).isTrue();
        assertThat(price(null).has("price")).isTrue();
        assertThat(price("0").has("price")).isTrue();
        assertThat(price("-1").has("price")).isTrue();
        assertThat(price("1.234").has("price")).isTrue();
        assertThat(price("1.230").has("price")).isTrue();
        assertThat(InputRules.normalizePrice(new BigDecimal("1"))).isEqualByComparingTo("1.00")
                .hasToString("1.00");
    }

    @Test
    @DisplayName("Description : 1000 caractères acceptés, 1001 refusés")
    void descriptionLimit() {
        FieldErrors ok = new FieldErrors();
        InputRules.checkDescription(ok, "d".repeat(1000));
        InputRules.checkDescription(ok, null);
        InputRules.checkDescription(ok, "");
        assertThat(ok.isEmpty()).isTrue();

        FieldErrors ko = new FieldErrors();
        InputRules.checkDescription(ko, "d".repeat(1001));
        assertThat(ko.has("description")).isTrue();
    }
}

package sn.isep.tprest.validation;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

import sn.isep.tprest.entity.Role;

/**
 * Règles de normalisation et de validation du sujet (étape IV).
 * <p>
 * Les longueurs sont comptées en caractères Unicode (points de code), pas en unités UTF-16.
 * Les messages ne recopient jamais la valeur reçue (un mot de passe ne doit pas apparaître).
 */
public final class InputRules {

    public static final int NAME_MIN = 2;
    public static final int NAME_MAX = 100;
    public static final int EMAIL_MAX = 254;
    public static final int EMAIL_LOCAL_MAX = 64;
    public static final int EMAIL_LABEL_MAX = 63;
    public static final int PASSWORD_MIN = 8;
    public static final int PASSWORD_MAX = 72;
    /** BCrypt ne prend en compte que les 72 premiers octets UTF-8. */
    public static final int BCRYPT_MAX_BYTES = 72;
    public static final int DESCRIPTION_MAX = 1000;
    public static final int PRICE_MAX_SCALE = 2;
    /** numeric(12,2) : 10 chiffres au plus avant la virgule. */
    public static final int PRICE_MAX_INTEGER_DIGITS = 10;

    private static final Pattern EMAIL_LOCAL =
            Pattern.compile("^[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+(\\.[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+)*$");
    private static final Pattern EMAIL_LABEL =
            Pattern.compile("^[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?$");
    private static final Pattern ALL_DIGITS = Pattern.compile("^[0-9]+$");

    private InputRules() {
    }

    // ------------------------------------------------------------------ normalisation

    /** Supprime les espaces aux extrémités (y compris espaces Unicode). */
    public static String normalizeName(String raw) {
        return raw == null ? null : raw.strip();
    }

    /** Supprime les espaces aux extrémités puis met en minuscules, indépendamment de la langue du système. */
    public static String normalizeEmail(String raw) {
        return raw == null ? null : raw.strip().toLowerCase(Locale.ROOT);
    }

    /** Prix accepté ramené à l'échelle 2 sans arrondi (1 devient 1.00 ; 12.34 reste 12.34). */
    public static BigDecimal normalizePrice(BigDecimal price) {
        return price.setScale(PRICE_MAX_SCALE);
    }

    public static int length(String value) {
        return value.codePointCount(0, value.length());
    }

    // ------------------------------------------------------------------ règles

    /** @param normalized valeur déjà nettoyée par {@link #normalizeName(String)} */
    public static void checkName(FieldErrors errors, String field, String normalized) {
        if (normalized == null) {
            errors.add(field, "Le nom est obligatoire");
        } else if (normalized.isEmpty()) {
            errors.add(field, "Le nom ne doit pas être vide ni composé uniquement d'espaces");
        } else {
            int n = length(normalized);
            if (n < NAME_MIN || n > NAME_MAX) {
                errors.add(field, "Le nom doit contenir entre " + NAME_MIN + " et " + NAME_MAX
                        + " caractères (espaces aux extrémités exclus)");
            }
        }
    }

    /** @param normalized valeur déjà nettoyée par {@link #normalizeEmail(String)} */
    public static void checkEmail(FieldErrors errors, String normalized) {
        if (normalized == null || normalized.isEmpty()) {
            errors.add("email", "L'email est obligatoire");
        } else if (length(normalized) > EMAIL_MAX) {
            errors.add("email", "L'email doit contenir au plus " + EMAIL_MAX + " caractères");
        } else if (!isValidEmailFormat(normalized)) {
            errors.add("email", "Le format de l'email est invalide");
        }
    }

    /**
     * Vérifie un mot de passe fourni, sans jamais le modifier.
     *
     * @param nullMessage message si la valeur est null (absente à la création, ou null explicite en PUT)
     */
    public static void checkPassword(FieldErrors errors, String raw, String nullMessage) {
        if (raw == null) {
            errors.add("password", nullMessage);
            return;
        }
        int n = length(raw);
        if (n < PASSWORD_MIN) {
            errors.add("password", "Le mot de passe doit contenir au moins " + PASSWORD_MIN + " caractères");
        } else if (n > PASSWORD_MAX) {
            errors.add("password", "Le mot de passe doit contenir au plus " + PASSWORD_MAX + " caractères");
        } else if (raw.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            errors.add("password", "Le mot de passe dépasse " + BCRYPT_MAX_BYTES
                    + " octets une fois encodé (limite de BCrypt) : réduisez les caractères accentués ou spéciaux");
        }
    }

    public static void checkRole(FieldErrors errors, Role role) {
        if (role == null) {
            errors.add("role", "Le rôle est obligatoire (USER ou ADMIN)");
        }
    }

    public static void checkDescription(FieldErrors errors, String description) {
        if (description != null && length(description) > DESCRIPTION_MAX) {
            errors.add("description", "La description doit contenir au plus " + DESCRIPTION_MAX + " caractères");
        }
    }

    public static void checkPrice(FieldErrors errors, BigDecimal price) {
        if (price == null) {
            errors.add("price", "Le prix est obligatoire");
        } else if (price.signum() <= 0) {
            errors.add("price", "Le prix doit être strictement positif");
        } else if (price.scale() > PRICE_MAX_SCALE) {
            errors.add("price", "Le prix doit avoir au plus deux chiffres après la virgule (aucun arrondi n'est appliqué)");
        } else if (price.precision() - price.scale() > PRICE_MAX_INTEGER_DIGITS) {
            errors.add("price", "Le prix doit avoir au plus " + PRICE_MAX_INTEGER_DIGITS + " chiffres avant la virgule");
        }
    }

    // ------------------------------------------------------------------ format email

    /**
     * Format pragmatique (RFC 5321) : partie locale ≤ 64 caractères, domaine en labels de 1 à 63
     * caractères séparés par des points, au moins deux labels, extension non numérique.
     */
    public static boolean isValidEmailFormat(String email) {
        int at = email.indexOf('@');
        if (at <= 0 || at != email.lastIndexOf('@') || at == email.length() - 1) {
            return false;
        }
        String local = email.substring(0, at);
        String domain = email.substring(at + 1);
        if (local.length() > EMAIL_LOCAL_MAX || !EMAIL_LOCAL.matcher(local).matches()) {
            return false;
        }
        String[] labels = domain.split("\\.", -1);
        if (labels.length < 2) {
            return false;
        }
        for (String label : labels) {
            if (label.length() > EMAIL_LABEL_MAX || !EMAIL_LABEL.matcher(label).matches()) {
                return false;
            }
        }
        return !ALL_DIGITS.matcher(labels[labels.length - 1]).matches();
    }
}

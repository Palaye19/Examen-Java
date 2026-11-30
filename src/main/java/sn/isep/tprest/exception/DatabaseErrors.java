package sn.isep.tprest.exception;

import java.sql.SQLException;
import java.util.Locale;

/**
 * Identifie précisément une violation d'une contrainte d'unicité donnée.
 * Les autres erreurs de base ne sont pas transformées en conflit d'email.
 */
public final class DatabaseErrors {

    /** Classe SQLSTATE 23 : violation de contrainte d'intégrité (MySQL : 23000, code 1062 pour un doublon). */
    private static final String INTEGRITY_VIOLATION_CLASS = "23";

    private DatabaseErrors() {
    }

    public static boolean isUniqueViolation(Throwable error, String constraintName) {
        String expected = constraintName.toLowerCase(Locale.ROOT);
        Throwable current = error;
        int depth = 0;
        while (current != null && depth++ < 20) {
            if (current instanceof org.hibernate.exception.ConstraintViolationException cve
                    && cve.getConstraintName() != null
                    && cve.getConstraintName().toLowerCase(Locale.ROOT).contains(expected)) {
                return true;
            }
            if (current instanceof SQLException sql
                    && sql.getSQLState() != null
                    && sql.getSQLState().startsWith(INTEGRITY_VIOLATION_CLASS)
                    && sql.getMessage() != null
                    && sql.getMessage().toLowerCase(Locale.ROOT).contains(expected)) {
                return true;
            }
            if (current.getCause() == current) {
                break;
            }
            current = current.getCause();
        }
        return false;
    }
}

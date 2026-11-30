package sn.isep.tprest.exception;

import java.util.Map;

/** Données invalides : 400 avec le détail par champ. */
public class ValidationException extends RuntimeException {

    private final transient Map<String, String> errors;

    public ValidationException(Map<String, String> errors) {
        super("Données invalides");
        this.errors = errors;
    }

    public Map<String, String> getErrors() {
        return errors;
    }
}

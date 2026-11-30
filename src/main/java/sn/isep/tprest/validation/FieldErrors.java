package sn.isep.tprest.validation;

import java.util.LinkedHashMap;
import java.util.Map;

import sn.isep.tprest.exception.ValidationException;

/** Collecte les erreurs par champ (une par champ, la première rencontrée) avant de refuser la requête. */
public class FieldErrors {

    private final Map<String, String> errors = new LinkedHashMap<>();

    public void add(String field, String message) {
        errors.putIfAbsent(field, message);
    }

    public boolean has(String field) {
        return errors.containsKey(field);
    }

    public boolean isEmpty() {
        return errors.isEmpty();
    }

    public Map<String, String> asMap() {
        return Map.copyOf(errors);
    }

    /** Lève une ValidationException (400) si au moins une règle n'est pas respectée. */
    public void throwIfAny() {
        if (!errors.isEmpty()) {
            throw new ValidationException(new LinkedHashMap<>(errors));
        }
    }
}

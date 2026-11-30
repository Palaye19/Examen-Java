package sn.isep.tprest.exception;

/** Connexion refusée : même message pour un email inconnu et un mauvais mot de passe (401). */
public class InvalidCredentialsException extends RuntimeException {

    public static final String MESSAGE = "Email ou mot de passe incorrect";

    public InvalidCredentialsException() {
        super(MESSAGE);
    }
}

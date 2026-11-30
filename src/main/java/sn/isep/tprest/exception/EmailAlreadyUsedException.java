package sn.isep.tprest.exception;

/** Email normalisé déjà attribué à un autre compte : 409. */
public class EmailAlreadyUsedException extends RuntimeException {

    public EmailAlreadyUsedException() {
        super("Cet email est déjà utilisé par un autre compte");
    }
}

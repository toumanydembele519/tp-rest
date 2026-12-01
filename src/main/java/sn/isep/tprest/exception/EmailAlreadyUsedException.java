package sn.isep.tprest.exception;

/** 409 : l'email normalise est deja utilise par un autre compte. */
public class EmailAlreadyUsedException extends RuntimeException {

    public EmailAlreadyUsedException() {
        super("Cet email est déjà utilisé");
    }
}

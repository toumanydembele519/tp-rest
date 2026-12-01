package sn.isep.tprest.exception;

/** 401 : message volontairement identique pour un email inconnu et un mauvais mot de passe. */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Email ou mot de passe incorrect");
    }
}

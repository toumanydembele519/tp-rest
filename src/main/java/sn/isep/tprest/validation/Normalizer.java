package sn.isep.tprest.validation;

import java.util.Locale;

/**
 * Normalisation appliquee AVANT la validation (dans les constructeurs des DTO).
 * Le mot de passe n'est jamais normalise : son contenu est conserve tel quel.
 */
public final class Normalizer {

    private Normalizer() {
    }

    /** Supprime les espaces aux extremites (espaces Unicode compris). */
    public static String trim(String value) {
        return value == null ? null : value.strip();
    }

    /** Supprime les espaces aux extremites puis passe en minuscules, independamment de la langue du systeme. */
    public static String email(String value) {
        return value == null ? null : value.strip().toLowerCase(Locale.ROOT);
    }
}

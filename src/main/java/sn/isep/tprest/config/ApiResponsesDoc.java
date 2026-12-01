package sn.isep.tprest.config;

/** Descriptions communes des codes de reponse documentes dans Swagger. */
public final class ApiResponsesDoc {

    public static final String R400 = "Données invalides, identifiant mal formé ou JSON illisible";
    public static final String R401 = "Token absent, invalide ou expiré";
    public static final String R403 = "Rôle insuffisant (ADMIN requis)";
    public static final String R404 = "Ressource inexistante";
    public static final String R409 = "Email déjà utilisé";

    private ApiResponsesDoc() {
    }
}

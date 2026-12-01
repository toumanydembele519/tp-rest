package sn.isep.tprest.exception;

/** 404 : produit ou utilisateur inexistant. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String resource, Long id) {
        super(resource + " introuvable (id=" + id + ")");
    }
}

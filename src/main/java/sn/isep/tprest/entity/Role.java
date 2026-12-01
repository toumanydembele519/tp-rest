package sn.isep.tprest.entity;

/**
 * Roles applicatifs. Stockes en base par leur libelle (USER / ADMIN), jamais par leur rang.
 * Spring Security les manipule sous la forme d'autorites prefixees : ROLE_USER, ROLE_ADMIN.
 */
public enum Role {
    USER,
    ADMIN;

    public String authority() {
        return "ROLE_" + name();
    }
}

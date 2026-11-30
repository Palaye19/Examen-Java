package sn.isep.tprest.entity;

/** Rôles de l'application. Stockés en base par leur libellé (EnumType.STRING). */
public enum Role {
    USER,
    ADMIN;

    /** Autorité Spring Security correspondante : hasRole("ADMIN") attend "ROLE_ADMIN". */
    public String authority() {
        return "ROLE_" + name();
    }
}

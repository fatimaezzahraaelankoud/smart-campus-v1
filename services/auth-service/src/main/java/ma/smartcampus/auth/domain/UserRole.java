package ma.smartcampus.auth.domain;

import ma.smartcampus.common.security.Roles;

public enum UserRole {
    ETUDIANT(Roles.ETUDIANT),
    ENSEIGNANT(Roles.ENSEIGNANT),
    ADMIN(Roles.ADMIN);

    private final String claimValue;

    UserRole(String claimValue) {
        this.claimValue = claimValue;
    }

    public String claimValue() {
        return claimValue;
    }
}

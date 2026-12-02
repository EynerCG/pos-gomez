package co.posgomez.domain.security;

/**
 * System roles (decision of 2026-12-01). The owner (Dueño) is the only one who sees every branch;
 * the admin (Administrador) works in a single branch.
 */
public enum Role {
    OWNER,
    ADMIN
}

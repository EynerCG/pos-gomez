package co.posgomez.persistence.security;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchJpa extends JpaRepository<BranchEntity, String> {
}

package co.posgomez.persistence.security;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StationJpa extends JpaRepository<StationEntity, String> {

    boolean existsByPrefix(String prefix);
}

package co.posgomez.persistence.security;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserJpa extends JpaRepository<UserEntity, String> {

    Optional<UserEntity> findByUsername(String username);
}

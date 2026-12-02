package co.posgomez.persistence.gold;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SettingsJpa extends JpaRepository<SettingsEntity, String> {
}

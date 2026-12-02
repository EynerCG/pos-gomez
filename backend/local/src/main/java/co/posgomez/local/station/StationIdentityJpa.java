package co.posgomez.local.station;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StationIdentityJpa extends JpaRepository<StationIdentityEntity, String> {
}

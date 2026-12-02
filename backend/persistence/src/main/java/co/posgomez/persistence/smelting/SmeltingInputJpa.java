package co.posgomez.persistence.smelting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SmeltingInputJpa extends JpaRepository<SmeltingInputEntity, String> {

    List<SmeltingInputEntity> findByLotId(String lotId);
}

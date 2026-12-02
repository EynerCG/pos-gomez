package co.posgomez.persistence.purchase;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SellerJpa extends JpaRepository<SellerEntity, String> {

    Optional<SellerEntity> findFirstByDocumentTypeAndDocumentNumberOrderByCreatedAtMsAsc(String type, String number);
}

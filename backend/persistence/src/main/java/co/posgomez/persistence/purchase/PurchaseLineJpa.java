package co.posgomez.persistence.purchase;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PurchaseLineJpa extends JpaRepository<PurchaseLineEntity, String> {

    List<PurchaseLineEntity> findByPurchaseIdOrderByPositionAsc(String purchaseId);
}

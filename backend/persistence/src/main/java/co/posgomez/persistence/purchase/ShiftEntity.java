package co.posgomez.persistence.purchase;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "shifts")
public class ShiftEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "branch_id", length = 36, nullable = false)
    String branchId;

    @Column(name = "station_id", length = 36)
    String stationId;

    @Column(name = "opening_cents", nullable = false)
    long openingCents;

    @Column(name = "opened_by", length = 36)
    String openedBy;

    @Column(name = "opened_at_ms", nullable = false)
    long openedAtMs;

    @Column(name = "status", length = 10, nullable = false)
    String status;

    @Column(name = "expected_cents")
    Long expectedCents;

    @Column(name = "counted_cents")
    Long countedCents;

    @Column(name = "difference_cents")
    Long differenceCents;

    @Column(name = "closed_by", length = 36)
    String closedBy;

    @Column(name = "closed_at_ms")
    Long closedAtMs;

    protected ShiftEntity() {
    }
}

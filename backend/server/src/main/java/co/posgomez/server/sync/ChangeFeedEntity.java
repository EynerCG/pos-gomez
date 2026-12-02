package co.posgomez.server.sync;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "change_feed")
public class ChangeFeedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long seq;

    @Column(name = "entity", length = 20, nullable = false)
    String entity;

    @Column(name = "entity_id", length = 36, nullable = false)
    String entityId;

    @Column(name = "branch_id", length = 36)
    String branchId;

    @Column(name = "origin_station_id", length = 36)
    String originStationId;

    @Column(name = "recorded_at_ms", nullable = false)
    long recordedAtMs;

    protected ChangeFeedEntity() {
    }
}

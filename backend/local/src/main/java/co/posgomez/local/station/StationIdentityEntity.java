package co.posgomez.local.station;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "station_identity")
public class StationIdentityEntity {

    static final String ID = "STATION";

    @Id
    @Column(length = 10)
    String id;

    @Column(name = "station_id", length = 36, nullable = false)
    String stationId;

    @Column(name = "branch_id", length = 36, nullable = false)
    String branchId;

    @Column(name = "prefix", length = 6, nullable = false)
    String prefix;

    @Column(name = "change_cursor", nullable = false)
    long changeCursor;

    protected StationIdentityEntity() {
    }
}

package com.flashticket.ticket;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "trip")
public class Trip {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trip_no", nullable = false, unique = true, length = 32)
    private String tripNo;

    @Column(name = "from_station_id", nullable = false)
    private Long fromStationId;

    @Column(name = "to_station_id", nullable = false)
    private Long toStationId;

    @Column(name = "depart_at", nullable = false)
    private Instant departAt;

    @Column(name = "arrive_at", nullable = false)
    private Instant arriveAt;

    @Column(name = "sale_status", nullable = false, length = 32)
    private String saleStatus;

    protected Trip() {
    }

    public Trip(
            String tripNo,
            Long fromStationId,
            Long toStationId,
            Instant departAt,
            Instant arriveAt,
            String saleStatus) {
        this.tripNo = tripNo;
        this.fromStationId = fromStationId;
        this.toStationId = toStationId;
        this.departAt = departAt;
        this.arriveAt = arriveAt;
        this.saleStatus = saleStatus;
    }

    public Long getId() {
        return id;
    }

    public String getTripNo() {
        return tripNo;
    }

    public Long getFromStationId() {
        return fromStationId;
    }

    public Long getToStationId() {
        return toStationId;
    }

    public Instant getDepartAt() {
        return departAt;
    }

    public Instant getArriveAt() {
        return arriveAt;
    }

    public String getSaleStatus() {
        return saleStatus;
    }
}

package com.safar.anomaly;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "anomaly_scores")
public class AnomalyScore {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "trip_id")
    private UUID tripId;

    @Column(name = "tourist_id", nullable = false)
    private UUID touristId;

    @Column(name = "safety_score", nullable = false)
    private int safetyScore;

    @Column(name = "engine", length = 16, nullable = false)
    private String engine;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "factors_json", nullable = false, columnDefinition = "jsonb")
    private String factorsJson;

    @Column(name = "computed_at", nullable = false)
    private Instant computedAt;

    protected AnomalyScore() {
    }

    public AnomalyScore(UUID tripId,
                        UUID touristId,
                        int safetyScore,
                        String engine,
                        String factorsJson,
                        Instant computedAt) {
        this.tripId = tripId;
        this.touristId = touristId;
        this.safetyScore = safetyScore;
        this.engine = engine;
        this.factorsJson = factorsJson;
        this.computedAt = computedAt != null ? computedAt : Instant.now();
    }

    @PrePersist
    void prePersist() {
        if (this.computedAt == null) {
            this.computedAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public UUID getTripId() {
        return tripId;
    }

    public UUID getTouristId() {
        return touristId;
    }

    public int getSafetyScore() {
        return safetyScore;
    }

    public String getEngine() {
        return engine;
    }

    public String getFactorsJson() {
        return factorsJson;
    }

    public Instant getComputedAt() {
        return computedAt;
    }
}

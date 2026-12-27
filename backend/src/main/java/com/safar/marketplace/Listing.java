package com.safar.marketplace;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.locationtech.jts.geom.Point;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "listings")
public class Listing {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "org_id", nullable = false)
    private UUID orgId;

    @Column(name = "title", length = 140, nullable = false)
    private String title;

    @Column(name = "category", length = 20, nullable = false)
    private String category;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "price_paise", nullable = false)
    private long pricePaise;

    @Column(name = "default_route_json", columnDefinition = "TEXT")
    private String defaultRouteJson;

    @Column(name = "location", columnDefinition = "geometry(Point,4326)")
    private Point location;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Listing() {
    }

    public Listing(UUID id,
                   UUID orgId,
                   String title,
                   String category,
                   String description,
                   long pricePaise,
                   String defaultRouteJson,
                   Point location,
                   boolean active) {
        this.id = id;
        this.orgId = orgId;
        this.title = title;
        this.category = category;
        this.description = description;
        this.pricePaise = pricePaise;
        this.defaultRouteJson = defaultRouteJson;
        this.location = location;
        this.active = active;
        this.createdAt = Instant.now();
    }

    @PrePersist
    void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrgId() {
        return orgId;
    }

    public String getTitle() {
        return title;
    }

    public String getCategory() {
        return category;
    }

    public String getDescription() {
        return description;
    }

    public long getPricePaise() {
        return pricePaise;
    }

    public String getDefaultRouteJson() {
        return defaultRouteJson;
    }

    public Point getLocation() {
        return location;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

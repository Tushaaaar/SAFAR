package com.safar.geofence.entity;

import jakarta.persistence.*;
import org.locationtech.jts.geom.Polygon;
import java.util.UUID;

@Entity
@Table(name="risk_zones")
public class RiskZone {
    @Id private UUID id;
    @Column(nullable=false, length=120) private String name;
    @Column(name="boundary", columnDefinition="geometry(Polygon,4326)", nullable=false)
    private Polygon boundary;
    protected RiskZone() {}
    public UUID getId(){return id;}
    public String getName(){return name;}
    public Polygon getBoundary(){return boundary;}
}

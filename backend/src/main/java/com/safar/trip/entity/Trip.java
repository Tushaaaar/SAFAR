package com.safar.trip.entity;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name="trips")
public class Trip {
    @Id
    private UUID id;
    @Column(name="status", nullable=false, length=30)
    private String status = "ACTIVE";
    protected Trip() {}
    public UUID getId(){return id;}
    public String getStatus(){return status;}
}

package com.driveeasy.crfms;

import jakarta.persistence.*;
import java.time.*;

@Entity
public class Complaint {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne public AppUser customer;
    @ManyToOne public Booking booking;
    @Column(length = 1000) public String details;
    public String status = "OPEN";   // OPEN, RESOLVED
    @Column(length = 1000) public String response;
    public LocalDateTime createdAt;
}

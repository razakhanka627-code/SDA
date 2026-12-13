package com.driveeasy.crfms;

import jakarta.persistence.*;
import java.time.*;

@Entity
public class Feedback {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne public Booking booking;
    @ManyToOne public AppUser customer;
    public int rating;
    @Column(length = 1000) public String remarks;
    public LocalDateTime createdAt;
}

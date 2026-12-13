package com.driveeasy.crfms;

import jakarta.persistence.*;
import java.time.*;

@Entity
public class Notification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne public AppUser user;
    @Column(length = 500) public String message;
    public LocalDateTime createdAt;
    public boolean seen;
}

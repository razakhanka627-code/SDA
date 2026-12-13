package com.driveeasy.crfms;

import jakarta.persistence.*;
import java.time.*;

@Entity
public class Booking {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne public AppUser customer;
    @ManyToOne public Vehicle vehicle;
    @ManyToOne public Branch pickupBranch;
    @ManyToOne public Branch returnBranch;
    public LocalDate startDate;
    public LocalDate endDate;
    public boolean selfDrive;
    @ManyToOne public AppUser driver;
    public String status;                  // CONFIRMED, PICKUP_RECORDED, RENTED, RETURNED, CANCELLED
    public double deposit;
    public double estimatedTotal;
    public LocalDateTime createdAt;
    public boolean agreementAccepted;
    public Integer pickupOdometer;
    public Double pickupFuel;
    public String pickupPhoto;
    public LocalDateTime pickupAt;
    public Integer returnOdometer;
    public Double returnFuel;
    public String returnPhoto;
    public LocalDateTime actualReturn;
}

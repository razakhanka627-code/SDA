package com.driveeasy.crfms;

import jakarta.persistence.*;
import java.time.*;

@Entity
public class Invoice {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @OneToOne public Booking booking;
    public double rent;
    public double driverCharge;
    public int lateHours;
    public double lateFine;
    public double fuelShortfall;
    public double fuelCharge;
    public int extraKm;
    public double extraMileage;
    public double damage;
    public double branchFee;
    public double total;
    public double deposit;
    public double refund;
    public double extraDue;
    public LocalDateTime createdAt;
}

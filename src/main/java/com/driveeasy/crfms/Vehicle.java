package com.driveeasy.crfms;

import jakarta.persistence.*;
import java.time.*;

@Entity
public class Vehicle {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String plate;
    public String model;
    @ManyToOne public Category category;
    @ManyToOne public Branch branch;
    public String transmission;            // Manual / Automatic
    public double dailyRate;
    public String photoPath;
    public String status = "AVAILABLE";    // AVAILABLE, BOOKED, RENTED, UNDER_MAINTENANCE
    public int odometer;
    public double fuelLevel = 40;          // litres
    public int serviceEveryKm = 5000;
    public int lastServiceKm;
    public LocalDate nextServiceDate;
    public boolean removed;
}

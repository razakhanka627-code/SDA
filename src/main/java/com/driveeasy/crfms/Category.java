package com.driveeasy.crfms;

import jakarta.persistence.*;
import java.time.*;

@Entity
public class Category {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String name;
    public double dailyRate;
    public double lateFinePerHour;
    public double extraKmRate;
    public int includedKmPerDay = 200;
}

package com.driveeasy.crfms;

import jakarta.persistence.*;
import java.time.*;

@Entity
public class Maintenance {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne public Vehicle vehicle;
    public String description;
    public LocalDate scheduledDate;
    public Integer odometerAtService;
    public double cost;
    public String status;   // SCHEDULED, IN_PROGRESS, DONE
}

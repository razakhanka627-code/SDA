package com.driveeasy.crfms;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "app_user")
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String name;
    @Column(unique = true) public String email;
    public String password;
    public String role;                 // CUSTOMER, STAFF, DRIVER, MANAGER, ADMIN
    public LocalDate dob;
    public String cnic;
    public String licenseNo;
    public LocalDate licenseExpiry;
    public String cnicPath;
    public String licensePath;
    public String verification = "NONE"; // NONE, PENDING, APPROVED, REJECTED
    public boolean blacklisted;
    public boolean active = true;
    public String driverStatus = "AVAILABLE"; // AVAILABLE, ON_TRIP, OFF_DUTY (drivers only)
    public Long branchId;
}

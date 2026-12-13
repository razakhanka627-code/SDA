package com.driveeasy.crfms;

import jakarta.persistence.*;
import java.time.*;

@Entity
public class Branch {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String name;
    public String city;
    public String address;
}

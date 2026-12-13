package com.driveeasy.crfms;

import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface VehicleRepo extends JpaRepository<Vehicle, Long> {
    List<Vehicle> findByRemovedFalse();
}

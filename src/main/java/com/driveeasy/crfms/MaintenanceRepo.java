package com.driveeasy.crfms;

import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface MaintenanceRepo extends JpaRepository<Maintenance, Long> {
    @Query("select m from Maintenance m where m.vehicle.id = :vid order by m.id desc")
    List<Maintenance> forVehicle(@Param("vid") Long vid);
    List<Maintenance> findAllByOrderByIdDesc();
}

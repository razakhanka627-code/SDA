package com.driveeasy.crfms;

import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface BookingRepo extends JpaRepository<Booking, Long> {
    @Query("select b from Booking b where b.customer.id = :id order by b.id desc")
    List<Booking> forCustomer(@Param("id") Long id);

    @Query("select b from Booking b where b.driver.id = :id order by b.id desc")
    List<Booking> forDriver(@Param("id") Long id);

    List<Booking> findByStatusIn(Collection<String> statuses);

    @Query("select count(b) from Booking b where b.vehicle.id = :vid and b.status in ('CONFIRMED','PICKUP_RECORDED','RENTED') and b.startDate <= :ed and b.endDate >= :sd")
    long countOverlap(@Param("vid") Long vid, @Param("sd") LocalDate start, @Param("ed") LocalDate end);

    @Query("select count(b) from Booking b where b.driver.id = :did and b.id <> :bid and b.status in ('CONFIRMED','PICKUP_RECORDED','RENTED') and b.startDate <= :ed and b.endDate >= :sd")
    long countDriverOverlap(@Param("did") Long did, @Param("bid") Long bid, @Param("sd") LocalDate start, @Param("ed") LocalDate end);

    @Query("select count(b) from Booking b where b.vehicle.id = :vid and b.status in ('CONFIRMED','PICKUP_RECORDED','RENTED')")
    long countOpen(@Param("vid") Long vid);
}

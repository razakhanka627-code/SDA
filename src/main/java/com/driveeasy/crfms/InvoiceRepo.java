package com.driveeasy.crfms;

import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface InvoiceRepo extends JpaRepository<Invoice, Long> {
    @Query("select i from Invoice i where i.booking.id = :id")
    Optional<Invoice> forBooking(@Param("id") Long id);
}

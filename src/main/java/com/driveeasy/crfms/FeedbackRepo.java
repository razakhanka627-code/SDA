package com.driveeasy.crfms;

import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface FeedbackRepo extends JpaRepository<Feedback, Long> {
    @Query("select f from Feedback f where f.customer.id = :id")
    List<Feedback> forCustomer(@Param("id") Long id);
}

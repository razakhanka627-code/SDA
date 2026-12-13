package com.driveeasy.crfms;

import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface ComplaintRepo extends JpaRepository<Complaint, Long> {
    @Query("select c from Complaint c where c.customer.id = :id order by c.id desc")
    List<Complaint> forCustomer(@Param("id") Long id);
    List<Complaint> findByStatusOrderByIdDesc(String status);
}

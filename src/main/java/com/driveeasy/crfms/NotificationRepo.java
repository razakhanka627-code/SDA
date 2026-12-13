package com.driveeasy.crfms;

import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface NotificationRepo extends JpaRepository<Notification, Long> {
    @Query("select n from Notification n where n.user.id = :id order by n.id desc")
    List<Notification> forUser(@Param("id") Long id);

    @Query("select count(n) from Notification n where n.user.id = :id and n.seen = false")
    long countUnread(@Param("id") Long id);

    @Query("select count(n) from Notification n where n.user.id = :id and n.message = :msg")
    long countSame(@Param("id") Long id, @Param("msg") String msg);
}

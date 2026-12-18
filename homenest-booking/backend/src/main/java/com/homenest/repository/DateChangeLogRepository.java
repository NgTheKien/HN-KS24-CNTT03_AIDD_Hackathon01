package com.homenest.repository;

import com.homenest.model.DateChangeLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DateChangeLogRepository extends JpaRepository<DateChangeLog, Long> {
  List<DateChangeLog> findByBookingIdOrderByIdAsc(Long bookingId);
}

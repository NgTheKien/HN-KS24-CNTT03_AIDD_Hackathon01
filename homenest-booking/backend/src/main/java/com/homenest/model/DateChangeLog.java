package com.homenest.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "date_change_logs")
public class DateChangeLog {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "booking_id", nullable = false)
  private Long bookingId;

  @Column(name = "old_check_in_date", nullable = false)
  private LocalDate oldCheckInDate;

  @Column(name = "new_check_in_date", nullable = false)
  private LocalDate newCheckInDate;

  @Column(name = "notice_days", nullable = false)
  private int noticeDays;

  @Column(nullable = false)
  private int fee;

  @Column(name = "changed_date", nullable = false)
  private LocalDate changedDate;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }

  public Long getBookingId() { return bookingId; }
  public void setBookingId(Long bookingId) { this.bookingId = bookingId; }

  public LocalDate getOldCheckInDate() { return oldCheckInDate; }
  public void setOldCheckInDate(LocalDate oldCheckInDate) { this.oldCheckInDate = oldCheckInDate; }

  public LocalDate getNewCheckInDate() { return newCheckInDate; }
  public void setNewCheckInDate(LocalDate newCheckInDate) { this.newCheckInDate = newCheckInDate; }

  public int getNoticeDays() { return noticeDays; }
  public void setNoticeDays(int noticeDays) { this.noticeDays = noticeDays; }

  public int getFee() { return fee; }
  public void setFee(int fee) { this.fee = fee; }

  public LocalDate getChangedDate() { return changedDate; }
  public void setChangedDate(LocalDate changedDate) { this.changedDate = changedDate; }
}

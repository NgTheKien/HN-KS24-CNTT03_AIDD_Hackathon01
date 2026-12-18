package com.homenest.service;

import com.homenest.dto.CreateBookingRequest;
import com.homenest.dto.DailyReportResponse;
import com.homenest.exception.ApiException;
import com.homenest.model.Booking;
import com.homenest.model.BookingStatus;
import com.homenest.model.DateChangeLog;
import com.homenest.model.Room;
import com.homenest.repository.BookingRepository;
import com.homenest.repository.DateChangeLogRepository;
import com.homenest.repository.RoomRepository;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
  public static final int MAX_NIGHTS = 14;
  public static final int MAX_CHANGE_COUNT = 2;
  public static final int FREE_NOTICE_DAYS = 7;
  public static final int MIDDLE_NOTICE_DAYS = 3;
  private static final List<BookingStatus> ACTIVE_STATUSES = List.of(BookingStatus.BOOKED, BookingStatus.CHECKED_IN);

  private final BookingRepository bookingRepository;
  private final RoomRepository roomRepository;
  private final DateChangeLogRepository dateChangeLogRepository;
  private final String configuredToday;

  public BookingService(
      BookingRepository bookingRepository,
      RoomRepository roomRepository,
      DateChangeLogRepository dateChangeLogRepository,
      @Value("${homenest.today:2026-12-18}") String configuredToday) {
    this.bookingRepository = bookingRepository;
    this.roomRepository = roomRepository;
    this.dateChangeLogRepository = dateChangeLogRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  /** A stay covers the nights from check-in up to the night before check-out. Stays overlap when they share a night. */
  public static boolean staysOverlap(LocalDate checkInA, LocalDate checkOutA, LocalDate checkInB, LocalDate checkOutB) {
    return checkInA.isBefore(checkOutB) && checkInB.isBefore(checkOutA);
  }

  public List<Room> listRooms() {
    return roomRepository.findAllByOrderByIdAsc();
  }

  public List<Booking> listBookings(String statusFilter, String minNightsFilter, String dateFilter) {
    BookingStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = BookingStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }
    Integer minNights = null;
    if (minNightsFilter != null && !minNightsFilter.isEmpty()) {
      if (!minNightsFilter.matches("^\\d+$")) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "minNights must be a whole number >= 1");
      }
      try {
        minNights = Integer.parseInt(minNightsFilter);
      } catch (NumberFormatException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "minNights must be a whole number >= 1");
      }
      if (minNights < 1) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "minNights must be a whole number >= 1");
      }
    }
    LocalDate date = null;
    if (dateFilter != null && !dateFilter.isEmpty()) {
      date = parseStrictDate(dateFilter, "date");
    }

    List<Booking> bookings = bookingRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final BookingStatus targetStatus = status;
      bookings = bookings.stream().filter(b -> b.getStatus() == targetStatus).toList();
    }
    if (minNights != null) {
      final int targetMinNights = minNights;
      bookings = bookings.stream()
          .filter(b -> ChronoUnit.DAYS.between(b.getCheckInDate(), b.getCheckOutDate()) >= targetMinNights)
          .toList();
    }
    if (date != null) {
      final LocalDate targetDate = date;
      bookings = bookings.stream()
          .filter(b -> !b.getCheckInDate().isAfter(targetDate) && b.getCheckOutDate().isAfter(targetDate))
          .toList();
    }
    return bookings;
  }

  private Booking findBooking(Long bookingId) {
    return bookingRepository.findById(bookingId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
  }

  public Map<String, Object> getBookingDetail(Long bookingId) {
    Booking booking = findBooking(bookingId);
    List<DateChangeLog> history = dateChangeLogRepository.findByBookingIdOrderByIdAsc(bookingId);
    return Map.of("booking", booking, "history", history);
  }

  private boolean hasConflict(Long roomId, Long ignoredBookingId, LocalDate checkIn, LocalDate checkOut) {
    return bookingRepository.findByRoomIdAndStatusIn(roomId, ACTIVE_STATUSES).stream()
        .filter(other -> !other.getId().equals(ignoredBookingId))
        .anyMatch(other -> staysOverlap(checkIn, checkOut, other.getCheckInDate(), other.getCheckOutDate()));
  }

  public Booking createBooking(CreateBookingRequest request) {
    if (request == null || request.getGuestName() == null || request.getGuestName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "guestName is required");
    }
    if (request.getRoomId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "roomId is required");
    }
    Room room = roomRepository.findById(request.getRoomId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Room not found"));
    LocalDate checkInDate = parseStrictDate(request.getCheckInDate(), "checkInDate");
    LocalDate checkOutDate = parseStrictDate(request.getCheckOutDate(), "checkOutDate");
    if (checkInDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "checkInDate cannot be in the past");
    }
    if (!checkOutDate.isAfter(checkInDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "checkOutDate must be after checkInDate");
    }
    long nights = ChronoUnit.DAYS.between(checkInDate, checkOutDate);
    if (nights > MAX_NIGHTS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A booking lasts at most 14 nights");
    }
    if (hasConflict(room.getId(), -1L, checkInDate, checkOutDate)) {
      throw new ApiException(HttpStatus.CONFLICT, "Room is already booked for these nights");
    }

    Booking booking = new Booking();
    booking.setRoom(room);
    booking.setGuestName(request.getGuestName().trim());
    booking.setCheckInDate(checkInDate);
    booking.setCheckOutDate(checkOutDate);
    booking.setNightlyRate(room.getNightlyRate());
    booking.setRoomCharge((int) nights * room.getNightlyRate());
    booking.setStatus(BookingStatus.BOOKED);
    return bookingRepository.save(booking);
  }

  public Booking checkIn(Long bookingId) {
    Booking booking = findBooking(bookingId);
    if (booking.getStatus() != BookingStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED bookings can be checked in");
    }
    LocalDate today = getToday();
    if (today.isBefore(booking.getCheckInDate()) || !today.isBefore(booking.getCheckOutDate())) {
      throw new ApiException(HttpStatus.CONFLICT, "Check-in is only allowed from checkInDate to the day before checkOutDate");
    }
    booking.setStatus(BookingStatus.CHECKED_IN);
    return bookingRepository.save(booking);
  }

  private int calculateChangeFee(int roomCharge, long noticeDays) {
    if (noticeDays >= FREE_NOTICE_DAYS) {
      return 0;
    }
    double percent = noticeDays >= MIDDLE_NOTICE_DAYS ? 0.10 : 0.25;
    return (int) Math.round(roomCharge * percent);
  }

  @Transactional
  public Map<String, Object> changeCheckInDate(Long bookingId, String rawNewCheckInDate) {
    LocalDate newCheckInDate = parseStrictDate(rawNewCheckInDate, "newCheckInDate");
    Booking booking = findBooking(bookingId);
    if (booking.getStatus() != BookingStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED bookings can change dates");
    }
    LocalDate today = getToday();
    LocalDate oldCheckInDate = booking.getCheckInDate();
    if (newCheckInDate.isBefore(today)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newCheckInDate cannot be in the past");
    }
    if (newCheckInDate.equals(oldCheckInDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newCheckInDate must differ from the current checkInDate");
    }
    if (oldCheckInDate.isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "The check-in date has already passed");
    }
    if (booking.getChangeCount() >= MAX_CHANGE_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum date change limit (2) reached");
    }
    long nights = ChronoUnit.DAYS.between(oldCheckInDate, booking.getCheckOutDate());
    LocalDate newCheckOutDate = newCheckInDate.plusDays(nights);
    if (hasConflict(booking.getRoom().getId(), booking.getId(), newCheckInDate, newCheckOutDate)) {
      throw new ApiException(HttpStatus.CONFLICT, "Room is already booked for the new nights");
    }

    long noticeDays = ChronoUnit.DAYS.between(today, oldCheckInDate);
    int fee = calculateChangeFee(booking.getRoomCharge(), noticeDays);
    booking.setCheckInDate(newCheckInDate);
    booking.setCheckOutDate(newCheckOutDate);
    booking.setChangeCount(booking.getChangeCount() + 1);
    booking.setChangeFee(booking.getChangeFee() + fee);
    Booking saved = bookingRepository.save(booking);

    DateChangeLog log = new DateChangeLog();
    log.setBookingId(bookingId);
    log.setOldCheckInDate(oldCheckInDate);
    log.setNewCheckInDate(newCheckInDate);
    log.setNoticeDays((int) noticeDays);
    log.setFee(fee);
    log.setChangedDate(today);
    dateChangeLogRepository.save(log);

    List<DateChangeLog> history = dateChangeLogRepository.findByBookingIdOrderByIdAsc(bookingId);
    return Map.of("booking", saved, "fee", fee, "history", history);
  }

  @Transactional
  public Booking cancelBooking(Long bookingId) {
    Booking booking = findBooking(bookingId);
    if (booking.getStatus() != BookingStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED bookings can be cancelled");
    }
    LocalDate today = getToday();
    if (booking.getCheckInDate().isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot cancel a booking after its check-in date");
    }

    long noticeDays = ChronoUnit.DAYS.between(today, booking.getCheckInDate());
    long nights = ChronoUnit.DAYS.between(booking.getCheckInDate(), booking.getCheckOutDate());
    long rawPenaltyNights = noticeDays >= FREE_NOTICE_DAYS ? 0 : (noticeDays >= MIDDLE_NOTICE_DAYS ? 1 : 2);
    long penaltyNights = Math.min(rawPenaltyNights, nights);

    int cancelFee = (int) penaltyNights * booking.getNightlyRate();
    int refundAmount = booking.getRoomCharge() - cancelFee;

    booking.setCancelFee(cancelFee);
    booking.setRefundAmount(refundAmount);
    booking.setStatus(BookingStatus.CANCELLED);
    booking.setCancelledDate(today);
    return bookingRepository.save(booking);
  }

  /**
   * Self-decided rule (Spec 2.3.2): allow moving BOOKED or CHECKED_IN bookings to another available
   * room of the same RoomType, keeping the original nightlyRate/roomCharge and not consuming changeCount.
   */
  @Transactional
  public Booking changeRoom(Long bookingId, Long newRoomId) {
    if (newRoomId == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newRoomId is required");
    }
    Booking booking = findBooking(bookingId);
    if (booking.getStatus() != BookingStatus.BOOKED && booking.getStatus() != BookingStatus.CHECKED_IN) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED or CHECKED_IN bookings can change rooms");
    }
    if (booking.getRoom().getId().equals(newRoomId)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newRoomId must differ from the current room");
    }
    Room newRoom = roomRepository.findById(newRoomId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Room not found"));
    if (newRoom.getRoomType() != booking.getRoom().getRoomType()) {
      throw new ApiException(HttpStatus.CONFLICT, "Can only change to a room of the same room type");
    }
    if (hasConflict(newRoom.getId(), booking.getId(), booking.getCheckInDate(), booking.getCheckOutDate())) {
      throw new ApiException(HttpStatus.CONFLICT, "Target room is already booked for these nights");
    }
    booking.setRoom(newRoom);
    return bookingRepository.save(booking);
  }

  public DailyReportResponse getDailyReport(String rawDate) {
    LocalDate date = parseStrictDate(rawDate, "date");
    int totalRooms = (int) roomRepository.count();
    List<Booking> allBookings = bookingRepository.findAllByOrderByIdAsc();

    List<Booking> stayingBookings = allBookings.stream()
        .filter(b -> b.getStatus() != BookingStatus.CANCELLED)
        .filter(b -> !b.getCheckInDate().isAfter(date) && b.getCheckOutDate().isAfter(date))
        .toList();

    int occupiedRooms = stayingBookings.size();
    int occupancyRate = totalRooms == 0 ? 0 : (occupiedRooms * 200 + totalRooms) / (totalRooms * 2);
    int roomRevenue = stayingBookings.stream().mapToInt(Booking::getNightlyRate).sum();
    int cancellationPenalty = allBookings.stream()
        .filter(b -> b.getStatus() == BookingStatus.CANCELLED && date.equals(b.getCancelledDate()))
        .mapToInt(Booking::getCancelFee)
        .sum();

    return new DailyReportResponse(date, totalRooms, occupiedRooms, occupancyRate, roomRevenue, cancellationPenalty);
  }
}

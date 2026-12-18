package com.homenest.controller;

import com.homenest.dto.ChangeDateRequest;
import com.homenest.dto.ChangeRoomRequest;
import com.homenest.dto.CreateBookingRequest;
import com.homenest.model.Booking;
import com.homenest.service.BookingService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {
  private final BookingService bookingService;

  public BookingController(BookingService bookingService) {
    this.bookingService = bookingService;
  }

  @GetMapping
  public Map<String, List<Booking>> listBookings(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String minNights,
      @RequestParam(required = false) String date) {
    return Map.of("bookings", bookingService.listBookings(status, minNights, date));
  }

  @GetMapping("/{id}")
  public Map<String, Object> getBookingDetail(@PathVariable Long id) {
    return bookingService.getBookingDetail(id);
  }

  @PostMapping
  public ResponseEntity<Map<String, Booking>> createBooking(@RequestBody CreateBookingRequest request) {
    Booking created = bookingService.createBooking(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("booking", created));
  }

  @PostMapping("/{id}/check-in")
  public Map<String, Booking> checkIn(@PathVariable Long id) {
    return Map.of("booking", bookingService.checkIn(id));
  }

  @PostMapping("/{id}/change-date")
  public Map<String, Object> changeCheckInDate(
      @PathVariable Long id,
      @RequestBody(required = false) ChangeDateRequest request) {
    String newCheckInDate = request != null ? request.getNewCheckInDate() : null;
    return bookingService.changeCheckInDate(id, newCheckInDate);
  }

  @PostMapping("/{id}/cancel")
  public Map<String, Booking> cancelBooking(@PathVariable Long id) {
    return Map.of("booking", bookingService.cancelBooking(id));
  }

  @PostMapping("/{id}/change-room")
  public Map<String, Booking> changeRoom(
      @PathVariable Long id,
      @RequestBody(required = false) ChangeRoomRequest request) {
    Long newRoomId = request != null ? request.getNewRoomId() : null;
    return Map.of("booking", bookingService.changeRoom(id, newRoomId));
  }
}

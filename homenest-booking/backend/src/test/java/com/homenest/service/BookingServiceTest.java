package com.homenest.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.homenest.dto.DailyReportResponse;
import com.homenest.exception.ApiException;
import com.homenest.model.Booking;
import com.homenest.model.BookingStatus;
import com.homenest.model.DateChangeLog;
import com.homenest.model.Room;
import com.homenest.model.RoomType;
import com.homenest.repository.BookingRepository;
import com.homenest.repository.DateChangeLogRepository;
import com.homenest.repository.RoomRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {
  @Mock private BookingRepository bookingRepository;
  @Mock private RoomRepository roomRepository;
  @Mock private DateChangeLogRepository dateChangeLogRepository;

  private BookingService service;
  private Room room101;
  private Room room102;
  private Room room201;

  @BeforeEach
  void setUp() {
    service = new BookingService(bookingRepository, roomRepository, dateChangeLogRepository, "2026-12-18");
    room101 = room(1L, "Room 101", RoomType.STANDARD, 400_000);
    room102 = room(2L, "Room 102", RoomType.STANDARD, 450_000);
    room201 = room(5L, "Room 201", RoomType.DELUXE, 800_000);
  }

  private Room room(Long id, String name, RoomType type, int rate) {
    Room r = new Room();
    r.setId(id);
    r.setName(name);
    r.setRoomType(type);
    r.setNightlyRate(rate);
    return r;
  }

  private Booking booking(Long id, Room room, String in, String out, BookingStatus status) {
    Booking b = new Booking();
    b.setId(id);
    b.setRoom(room);
    b.setGuestName("Guest " + id);
    b.setCheckInDate(LocalDate.parse(in));
    b.setCheckOutDate(LocalDate.parse(out));
    b.setNightlyRate(room.getNightlyRate());
    int nights = (int) java.time.temporal.ChronoUnit.DAYS.between(b.getCheckInDate(), b.getCheckOutDate());
    b.setRoomCharge(nights * room.getNightlyRate());
    b.setStatus(status);
    return b;
  }

  @Test
  void listBookings_filtersByDateInclusiveCheckInExclusiveCheckOut_andMinNights() {
    Booking b1 = booking(1L, room101, "2026-12-18", "2026-12-20", BookingStatus.BOOKED);
    Booking b4 = booking(4L, room201, "2026-12-17", "2026-12-18", BookingStatus.CHECKED_IN);
    Booking b6 = booking(6L, room102, "2026-12-22", "2026-12-25", BookingStatus.BOOKED);
    when(bookingRepository.findAllByOrderByIdAsc()).thenReturn(List.of(b1, b4, b6));

    List<Booking> on18 = service.listBookings(null, null, "2026-12-18");
    assertEquals(List.of(1L), on18.stream().map(Booking::getId).toList());

    List<Booking> min3 = service.listBookings("BOOKED", "3", null);
    assertEquals(List.of(6L), min3.stream().map(Booking::getId).toList());

    for (String bad : List.of("0", "-1", "2.5", "abc")) {
      ApiException ex = assertThrows(ApiException.class, () -> service.listBookings(null, bad, null));
      assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }
  }

  @Test
  void checkIn_allowsOnTimeAndLateArrival_rejectsEarlyAndCheckoutDay() {
    Booking late = booking(14L, room201, "2026-12-17", "2026-12-19", BookingStatus.BOOKED);
    when(bookingRepository.findById(14L)).thenReturn(Optional.of(late));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
    assertEquals(BookingStatus.CHECKED_IN, service.checkIn(14L).getStatus());

    Booking early = booking(2L, room102, "2026-12-19", "2026-12-21", BookingStatus.BOOKED);
    when(bookingRepository.findById(2L)).thenReturn(Optional.of(early));
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> service.checkIn(2L)).getStatus());

    Booking checkoutDay = booking(99L, room102, "2026-12-16", "2026-12-18", BookingStatus.BOOKED);
    when(bookingRepository.findById(99L)).thenReturn(Optional.of(checkoutDay));
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> service.checkIn(99L)).getStatus());
  }

  @Test
  void changeCheckInDate_calculatesFeesOnce_andIgnoresCancelledBookings() {
    Booking b6 = booking(6L, room102, "2026-12-22", "2026-12-25", BookingStatus.BOOKED);
    b6.setNightlyRate(550_000);
    b6.setRoomCharge(1_650_000);
    when(bookingRepository.findById(6L)).thenReturn(Optional.of(b6));
    when(bookingRepository.findByRoomIdAndStatusIn(any(), any())).thenReturn(List.of(b6));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
    when(dateChangeLogRepository.findByBookingIdOrderByIdAsc(6L)).thenReturn(List.of(new DateChangeLog()));

    Map<String, Object> res = service.changeCheckInDate(6L, "2026-12-26");
    assertEquals(165_000, res.get("fee"));
    assertEquals(165_000, b6.getChangeFee());
    assertEquals(1, b6.getChangeCount());
    assertEquals(LocalDate.parse("2026-12-29"), b6.getCheckOutDate());
  }

  @Test
  void cancelBooking_capsPenaltyAtStayNights() {
    Booking oneNight = booking(13L, room201, "2026-12-19", "2026-12-20", BookingStatus.BOOKED);
    oneNight.setNightlyRate(850_000);
    oneNight.setRoomCharge(850_000);
    when(bookingRepository.findById(13L)).thenReturn(Optional.of(oneNight));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

    Booking cancelled = service.cancelBooking(13L);
    assertEquals(BookingStatus.CANCELLED, cancelled.getStatus());
    assertEquals(850_000, cancelled.getCancelFee());
    assertEquals(0, cancelled.getRefundAmount());
    assertEquals(LocalDate.parse("2026-12-18"), cancelled.getCancelledDate());
  }

  @Test
  void changeRoom_sameTypeKeepsRateAndChangeCount_crossTypeRejected() {
    Booking b1 = booking(1L, room101, "2026-12-18", "2026-12-20", BookingStatus.BOOKED);
    when(bookingRepository.findById(1L)).thenReturn(Optional.of(b1));
    when(roomRepository.findById(2L)).thenReturn(Optional.of(room102));
    when(roomRepository.findById(5L)).thenReturn(Optional.of(room201));
    when(bookingRepository.findByRoomIdAndStatusIn(2L, List.of(BookingStatus.BOOKED, BookingStatus.CHECKED_IN)))
        .thenReturn(List.of());
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> service.changeRoom(1L, 5L)).getStatus());

    Booking moved = service.changeRoom(1L, 2L);
    assertEquals(2L, moved.getRoom().getId());
    assertEquals(400_000, moved.getNightlyRate());
    assertEquals(800_000, moved.getRoomCharge());
    assertEquals(0, moved.getChangeCount());
  }

  @Test
  void dailyReport_roundsHalfUpAndCountsRevenueAndPenalty() {
    Booking b1 = booking(1L, room101, "2026-12-18", "2026-12-20", BookingStatus.BOOKED);
    Booking b2 = booking(2L, room102, "2026-12-18", "2026-12-19", BookingStatus.CHECKED_IN);
    Booking b3 = booking(3L, room201, "2026-12-17", "2026-12-19", BookingStatus.CHECKED_IN);
    Booking cancelled = booking(11L, room101, "2026-12-18", "2026-12-20", BookingStatus.CANCELLED);
    cancelled.setCancelFee(400_000);
    cancelled.setCancelledDate(LocalDate.parse("2026-12-18"));

    when(roomRepository.count()).thenReturn(8L);
    when(bookingRepository.findAllByOrderByIdAsc()).thenReturn(List.of(b1, b2, b3, cancelled));

    DailyReportResponse report = service.getDailyReport("2026-12-18");
    assertEquals(3, report.getOccupiedRooms());
    assertEquals(38, report.getOccupancyRate());
    assertEquals(1_650_000, report.getRoomRevenue());
    assertEquals(400_000, report.getCancellationPenalty());
  }
}

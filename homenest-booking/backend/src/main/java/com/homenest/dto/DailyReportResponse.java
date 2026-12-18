package com.homenest.dto;

import java.time.LocalDate;

public class DailyReportResponse {
  private final LocalDate date;
  private final int totalRooms;
  private final int occupiedRooms;
  private final int occupancyRate;
  private final int roomRevenue;
  private final int cancellationPenalty;

  public DailyReportResponse(
      LocalDate date,
      int totalRooms,
      int occupiedRooms,
      int occupancyRate,
      int roomRevenue,
      int cancellationPenalty) {
    this.date = date;
    this.totalRooms = totalRooms;
    this.occupiedRooms = occupiedRooms;
    this.occupancyRate = occupancyRate;
    this.roomRevenue = roomRevenue;
    this.cancellationPenalty = cancellationPenalty;
  }

  public LocalDate getDate() { return date; }
  public int getTotalRooms() { return totalRooms; }
  public int getOccupiedRooms() { return occupiedRooms; }
  public int getOccupancyRate() { return occupancyRate; }
  public int getRoomRevenue() { return roomRevenue; }
  public int getCancellationPenalty() { return cancellationPenalty; }
}

package com.deskhub.service;

import com.deskhub.exception.ApiException;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingStatus;
import com.deskhub.model.ZoneType;
import com.deskhub.repository.BookingRepository;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ReportService {
  private static final List<ZoneType> REPORT_ORDER = List.of(ZoneType.OPEN, ZoneType.QUIET, ZoneType.PRIVATE);

  private final BookingRepository bookingRepository;

  public ReportService(BookingRepository bookingRepository) {
    this.bookingRepository = bookingRepository;
  }

  public Map<String, Object> getMonthlyReport(String month) {
    if (month == null || !month.matches("^\\d{4}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month must be in YYYY-MM format");
    }
    YearMonth targetMonth;
    try {
      targetMonth = YearMonth.parse(month);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month is not a valid calendar month");
    }

    Map<ZoneType, Integer> counts = new EnumMap<>(ZoneType.class);
    Map<ZoneType, Integer> revenues = new EnumMap<>(ZoneType.class);
    for (ZoneType type : REPORT_ORDER) {
      counts.put(type, 0);
      revenues.put(type, 0);
    }

    List<Booking> completed = bookingRepository.findByStatusIn(List.of(BookingStatus.COMPLETED));
    for (Booking booking : completed) {
      if (booking.getCheckoutDate() == null || !YearMonth.from(booking.getCheckoutDate()).equals(targetMonth)) {
        continue;
      }
      ZoneType type = booking.getZone().getZoneType();
      int bookingRevenue = booking.getBookingFee()
          + booking.getExtensionFee()
          + booking.getOverstayFee()
          + booking.getCardFee();
      counts.put(type, counts.get(type) + 1);
      revenues.put(type, revenues.get(type) + bookingRevenue);
    }

    List<Map<String, Object>> groups = new ArrayList<>();
    int totalBookings = 0;
    int totalRevenue = 0;
    for (ZoneType type : REPORT_ORDER) {
      int count = counts.get(type);
      int revenue = revenues.get(type);
      totalBookings += count;
      totalRevenue += revenue;
      Map<String, Object> group = new LinkedHashMap<>();
      group.put("zoneType", type.name());
      group.put("bookingCount", count);
      group.put("revenue", revenue);
      groups.add(group);
    }

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("month", month);
    result.put("groups", groups);
    result.put("totalBookings", totalBookings);
    result.put("totalRevenue", totalRevenue);
    return result;
  }
}

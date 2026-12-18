package com.deskhub.service;

import com.deskhub.dto.CheckOutRequest;
import com.deskhub.dto.CreateBookingRequest;
import com.deskhub.dto.ExtendBookingRequest;
import com.deskhub.model.ExtensionLog;
import com.deskhub.repository.ExtensionLogRepository;
import com.deskhub.exception.ApiException;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingStatus;
import com.deskhub.model.Zone;
import com.deskhub.model.ZoneType;
import com.deskhub.repository.BookingRepository;
import com.deskhub.repository.ZoneRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
  public static final int MAX_BOOKING_DAYS = 14;
  public static final int MAX_EXTENSIONS = 3;
  public static final int MAX_CUSTOMER_ACTIVE_DAYS = 20;
  public static final int MAX_OVERSTAY_DAYS = 3;
  public static final int LOST_CARD_FEE = 200000;
  private static final List<BookingStatus> ACTIVE_STATUSES = List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE);

  private final BookingRepository bookingRepository;
  private final ZoneRepository zoneRepository;
  private final ExtensionLogRepository extensionLogRepository;
  private final String configuredToday;

  public BookingService(
      BookingRepository bookingRepository,
      ZoneRepository zoneRepository,
      ExtensionLogRepository extensionLogRepository,
      @Value("${deskhub.today:2026-12-15}") String configuredToday) {
    this.bookingRepository = bookingRepository;
    this.zoneRepository = zoneRepository;
    this.extensionLogRepository = extensionLogRepository;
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

  /** Number of days of a period, counting both the first and the last day. */
  public static int lengthOf(LocalDate startDate, LocalDate endDate) {
    return (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
  }

  public List<Zone> listZones() {
    return zoneRepository.findAllByOrderByIdAsc();
  }

  public List<Booking> listBookings(String statusFilter, String zoneTypeFilter, String keyword) {
    BookingStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = BookingStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }

    ZoneType zoneType = null;
    if (zoneTypeFilter != null && !zoneTypeFilter.isEmpty()) {
      try {
        zoneType = ZoneType.valueOf(zoneTypeFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid zoneType filter");
      }
    }

    List<Booking> bookings = bookingRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final BookingStatus targetStatus = status;
      bookings = bookings.stream().filter(b -> b.getStatus() == targetStatus).toList();
    }
    if (zoneType != null) {
      final ZoneType targetZoneType = zoneType;
      bookings = bookings.stream().filter(b -> b.getZone().getZoneType() == targetZoneType).toList();
    }
    if (keyword != null) {
      String trimmed = keyword.trim();
      if (!trimmed.isEmpty()) {
        String lowered = trimmed.toLowerCase(Locale.ROOT);
        bookings = bookings.stream()
            .filter(b -> b.getCustomerName() != null
                && b.getCustomerName().toLowerCase(Locale.ROOT).contains(lowered))
            .toList();
      }
    }
    return bookings;
  }

  /** True when on at least one day of the period every seat of the zone is held by other bookings. */
  private boolean isZoneFull(Zone zone, LocalDate start, LocalDate end, Long excludeBookingId) {
    List<Booking> holding = bookingRepository.findByZoneIdAndStatusIn(zone.getId(), ACTIVE_STATUSES);
    for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
      final LocalDate current = day;
      long used = holding.stream()
          .filter(other -> excludeBookingId == null || !other.getId().equals(excludeBookingId))
          .filter(other -> !other.getStartDate().isAfter(current) && !other.getEndDate().isBefore(current))
          .count();
      if (used >= zone.getSeatCount()) {
        return true;
      }
    }
    return false;
  }

  public Booking createBooking(CreateBookingRequest request) {
    if (request == null || request.getCustomerName() == null || request.getCustomerName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "customerName is required");
    }
    if (request.getZoneId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "zoneId is required");
    }
    Zone zone = zoneRepository.findById(request.getZoneId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Zone not found"));
    LocalDate startDate = parseStrictDate(request.getStartDate(), "startDate");
    LocalDate endDate = parseStrictDate(request.getEndDate(), "endDate");
    if (startDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startDate cannot be in the past");
    }
    if (endDate.isBefore(startDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "endDate cannot be before startDate");
    }
    int days = lengthOf(startDate, endDate);
    if (days > MAX_BOOKING_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A booking lasts at most 14 days");
    }
    if (isZoneFull(zone, startDate, endDate, null)) {
      throw new ApiException(HttpStatus.CONFLICT, "The zone has no free seat on at least one day of this period");
    }

    Booking booking = new Booking();
    booking.setZone(zone);
    booking.setCustomerName(request.getCustomerName().trim());
    booking.setStartDate(startDate);
    booking.setEndDate(endDate);
    booking.setBookingFee(days * zone.getDailyRate());
    booking.setDeposit(zone.getDeposit());
    booking.setStatus(BookingStatus.RESERVED);
    return bookingRepository.save(booking);
  }

  @Transactional
  public Booking checkIn(Long id) {
    Booking booking = bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (booking.getStatus() != BookingStatus.RESERVED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RESERVED bookings can be checked in");
    }
    LocalDate today = getToday();
    if (today.isBefore(booking.getStartDate()) || today.isAfter(booking.getEndDate())) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot check in outside the booking period");
    }
    booking.setStatus(BookingStatus.ACTIVE);
    return bookingRepository.save(booking);
  }

  private int parseExtraDays(ExtendBookingRequest request) {
    if (request == null || request.getExtraDays() == null || request.getExtraDays().isNull()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraDays must be an integer between 1 and 10");
    }
    JsonNode node = request.getExtraDays();
    if (!node.isNumber() || !node.isIntegralNumber() || !node.canConvertToInt()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraDays must be an integer between 1 and 10");
    }
    int extraDays = node.asInt();
    if (extraDays < 1 || extraDays > 10) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraDays must be an integer between 1 and 10");
    }
    return extraDays;
  }

  private int calculateExtensionFee(int dailyRate, int extraDays) {
    int fullPriceDays = Math.min(extraDays, 5);
    int discountedDays = Math.max(extraDays - 5, 0);
    int discountedFee = BigDecimal.valueOf(dailyRate)
        .multiply(BigDecimal.valueOf(discountedDays))
        .multiply(new BigDecimal("0.7"))
        .setScale(0, RoundingMode.HALF_UP)
        .intValueExact();
    return dailyRate * fullPriceDays + discountedFee;
  }

  @Transactional
  public Map<String, Object> extendBooking(Long id, ExtendBookingRequest request) {
    int extraDays = parseExtraDays(request);
    Booking booking = bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));

    if (!ACTIVE_STATUSES.contains(booking.getStatus())) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RESERVED or ACTIVE bookings can be extended");
    }

    LocalDate today = getToday();
    if (booking.getEndDate().isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot extend a booking whose endDate is before today");
    }
    if (booking.getExtensionCount() >= MAX_EXTENSIONS) {
      throw new ApiException(HttpStatus.CONFLICT, "A booking can be extended at most 3 times");
    }

    LocalDate oldEnd = booking.getEndDate();
    LocalDate newEnd = oldEnd.plusDays(extraDays);

    int otherCustomerDays = bookingRepository.findByStatusIn(ACTIVE_STATUSES).stream()
        .filter(other -> !other.getId().equals(booking.getId()))
        .filter(other -> other.getCustomerName().equals(booking.getCustomerName()))
        .mapToInt(other -> lengthOf(other.getStartDate(), other.getEndDate()))
        .sum();
    int totalCustomerDays = otherCustomerDays + lengthOf(booking.getStartDate(), newEnd);
    if (totalCustomerDays > MAX_CUSTOMER_ACTIVE_DAYS) {
      throw new ApiException(HttpStatus.CONFLICT, "Customer total active/reserved days cannot exceed 20");
    }

    if (isZoneFull(booking.getZone(), oldEnd.plusDays(1), newEnd, booking.getId())) {
      throw new ApiException(HttpStatus.CONFLICT, "The zone has no free seat on at least one added day");
    }

    int fee = calculateExtensionFee(booking.getZone().getDailyRate(), extraDays);
    booking.setEndDate(newEnd);
    booking.setExtensionCount(booking.getExtensionCount() + 1);
    booking.setExtensionFee(booking.getExtensionFee() + fee);
    Booking savedBooking = bookingRepository.save(booking);

    ExtensionLog log = new ExtensionLog();
    log.setBookingId(savedBooking.getId());
    log.setOldEndDate(oldEnd);
    log.setNewEndDate(newEnd);
    log.setExtraDays(extraDays);
    log.setFee(fee);
    log.setExtendedOn(today);
    extensionLogRepository.save(log);

    List<ExtensionLog> history = extensionLogRepository.findByBookingIdOrderByIdAsc(savedBooking.getId());
    return Map.of("booking", savedBooking, "fee", fee, "history", history);
  }

  public List<ExtensionLog> getExtensions(Long id) {
    if (!bookingRepository.existsById(id)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Booking not found");
    }
    return extensionLogRepository.findByBookingIdOrderByIdAsc(id);
  }

  private boolean parseCardReturned(CheckOutRequest request) {
    if (request == null || request.getCardReturned() == null || request.getCardReturned().isNull()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "cardReturned is required and must be a boolean");
    }
    JsonNode node = request.getCardReturned();
    if (node.isBoolean()) {
      return node.asBoolean();
    }
    if (node.isTextual()) {
      String text = node.asText();
      if ("true".equals(text)) return true;
      if ("false".equals(text)) return false;
    }
    throw new ApiException(HttpStatus.BAD_REQUEST, "cardReturned must be a boolean (true or false)");
  }

  @Transactional
  public Booking checkOut(Long id, CheckOutRequest request) {
    boolean cardReturned = parseCardReturned(request);
    Booking booking = bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (booking.getStatus() != BookingStatus.ACTIVE) {
      throw new ApiException(HttpStatus.CONFLICT, "Only ACTIVE bookings can be checked out");
    }

    LocalDate today = getToday();
    int overdueDays = (int) Math.max(0, ChronoUnit.DAYS.between(booking.getEndDate(), today));
    int overstayFee = booking.getZone().getDailyRate() * Math.min(overdueDays, MAX_OVERSTAY_DAYS);
    int cardFee = cardReturned ? 0 : LOST_CARD_FEE;
    int totalDue = overstayFee + cardFee;

    int deposit = booking.getDeposit();
    int refundAmount = deposit >= totalDue ? deposit - totalDue : 0;
    int extraCharge = deposit >= totalDue ? 0 : totalDue - deposit;

    booking.setOverstayFee(overstayFee);
    booking.setCardFee(cardFee);
    booking.setRefundAmount(refundAmount);
    booking.setExtraCharge(extraCharge);
    booking.setStatus(BookingStatus.COMPLETED);
    booking.setCheckoutDate(today);
    return bookingRepository.save(booking);
  }
}

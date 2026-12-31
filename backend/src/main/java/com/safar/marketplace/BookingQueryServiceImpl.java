package com.safar.marketplace;

import com.safar.billing.PaymentBillingService;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Primary
public class BookingQueryServiceImpl implements BookingQueryService {

    private static final List<String> HOLDABLE_STATUSES = List.of("IN_TRANSIT", "CONFIRMED", "CHECKED_IN");

    private final BookingRepository bookingRepository;
    private final ListingRepository listingRepository;
    private final OperatorOrgRepository operatorOrgRepository;
    private final PaymentBillingService paymentBillingService;

    public BookingQueryServiceImpl(BookingRepository bookingRepository,
                                   ListingRepository listingRepository,
                                   OperatorOrgRepository operatorOrgRepository,
                                   PaymentBillingService paymentBillingService) {
        this.bookingRepository = bookingRepository;
        this.listingRepository = listingRepository;
        this.operatorOrgRepository = operatorOrgRepository;
        this.paymentBillingService = paymentBillingService;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BookingSummaryView> findById(UUID bookingId) {
        if (bookingId == null) {
            return Optional.empty();
        }
        return bookingRepository.findById(bookingId).map(b -> {
            String category = listingRepository.findById(b.getListingId())
                    .map(Listing::getCategory)
                    .orElse("CAB");
            return toSummaryView(b, category);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, BookingSummaryView> findByIds(Set<UUID> bookingIds) {
        if (bookingIds == null || bookingIds.isEmpty()) {
            return Map.of();
        }
        List<Booking> bookings = bookingRepository.findAllById(bookingIds);
        if (bookings.isEmpty()) {
            return Map.of();
        }
        Set<UUID> listingIds = bookings.stream().map(Booking::getListingId).collect(Collectors.toSet());
        Map<UUID, Listing> listingsById = listingRepository.findAllById(listingIds)
                .stream()
                .collect(Collectors.toMap(Listing::getId, Function.identity()));

        Map<UUID, BookingSummaryView> out = new LinkedHashMap<>(bookings.size());
        for (Booking b : bookings) {
            Listing listing = listingsById.get(b.getListingId());
            String category = listing != null ? listing.getCategory() : "CAB";
            out.put(b.getId(), toSummaryView(b, category));
        }
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findActiveBookingToHold(UUID touristId, UUID tripId) {
        if (tripId != null) {
            Optional<Booking> byTrip = bookingRepository.findByTripId(tripId);
            if (byTrip.isPresent()) {
                return Optional.of(byTrip.get().getId());
            }
        }
        if (touristId == null) {
            return Optional.empty();
        }
        List<Booking> active = bookingRepository.findByTouristIdAndStatusInOrderByCreatedAtDesc(touristId, HOLDABLE_STATUSES);
        return active.stream()
                .filter(b -> "IN_TRANSIT".equalsIgnoreCase(b.getStatus()))
                .findFirst()
                .or(() -> active.stream().findFirst())
                .map(Booking::getId);
    }

    @Override
    @Transactional
    public void attachTripToBooking(UUID bookingId, UUID tripId, UUID operatorUserId) {
        bookingRepository.findById(bookingId).ifPresent(booking -> {
            if ("CANCELLED".equalsIgnoreCase(booking.getStatus())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot attach trip to a cancelled booking");
            }
            booking.setTripId(tripId);
            booking.setStatus("IN_TRANSIT");
            bookingRepository.save(booking);
        });
    }

    @Override
    @Transactional
    public void markTripBookingCompleted(UUID bookingId) {
        bookingRepository.findById(bookingId).ifPresent(booking -> {
            booking.setStatus("COMPLETED");
            bookingRepository.save(booking);
            paymentBillingService.releaseSettlementForBooking(booking.getId(), "CAB_TRIP_COMPLETED");
        });
    }

    @Override
    @Transactional
    public void markBookingConfirmedIfPending(UUID bookingId) {
        if (bookingId == null) {
            return;
        }
        bookingRepository.findById(bookingId).ifPresent(booking -> {
            if ("PENDING_PAYMENT".equalsIgnoreCase(booking.getStatus())) {
                booking.setStatus("CONFIRMED");
                bookingRepository.save(booking);
            }
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findOrgIdByOwnerUserId(UUID ownerUserId) {
        if (ownerUserId == null) {
            return Optional.empty();
        }
        return operatorOrgRepository.findByOwnerUserId(ownerUserId).map(OperatorOrg::getId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OperatorOrgSummaryView> findOrgSummaryByOwnerUserId(UUID ownerUserId) {
        if (ownerUserId == null) {
            return Optional.empty();
        }
        return operatorOrgRepository.findByOwnerUserId(ownerUserId)
                .map(org -> new OperatorOrgSummaryView(
                        org.getId(),
                        org.getOrgName(),
                        org.getCategory(),
                        org.getCity(),
                        org.getGstin(),
                        org.isVerifiedBadge()
                ));
    }

    private static BookingSummaryView toSummaryView(Booking b, String category) {
        return new BookingSummaryView(
                b.getId(),
                b.getBookingCode(),
                b.getTouristId(),
                b.getOrgId(),
                b.getListingId(),
                category,
                b.getTripId(),
                b.getGrossPaise(),
                b.getStatus()
        );
    }
}

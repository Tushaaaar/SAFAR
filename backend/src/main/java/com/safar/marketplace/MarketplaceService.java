package com.safar.marketplace;

import com.safar.billing.CommissionQuote;
import com.safar.billing.PaymentBillingService;
import com.safar.billing.PaymentOrderView;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MarketplaceService {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);
    private static final Set<String> CATEGORIES = Set.of("HOTEL", "CAB", "BIKE", "TOUR");

    private final ListingRepository listingRepository;
    private final OperatorOrgRepository operatorOrgRepository;
    private final BookingRepository bookingRepository;
    private final TouristLookupService touristLookupService;
    private final PaymentBillingService paymentBillingService;
    private final SecureRandom secureRandom = new SecureRandom();

    public MarketplaceService(ListingRepository listingRepository,
                              OperatorOrgRepository operatorOrgRepository,
                              BookingRepository bookingRepository,
                              TouristLookupService touristLookupService,
                              PaymentBillingService paymentBillingService) {
        this.listingRepository = listingRepository;
        this.operatorOrgRepository = operatorOrgRepository;
        this.bookingRepository = bookingRepository;
        this.touristLookupService = touristLookupService;
        this.paymentBillingService = paymentBillingService;
    }

    @Transactional(readOnly = true)
    public List<ListingResponse> listPublicListings(String category) {
        List<Listing> active = listingRepository.findByActiveTrueOrderByCreatedAtAsc();
        if (category != null && !category.isBlank()) {
            String upper = category.trim().toUpperCase(Locale.ROOT);
            active = active.stream().filter(l -> upper.equalsIgnoreCase(l.getCategory())).toList();
        }
        Map<UUID, OperatorOrg> orgs = operatorOrgRepository.findAllById(
                active.stream().map(Listing::getOrgId).collect(Collectors.toSet())
        ).stream().collect(Collectors.toMap(OperatorOrg::getId, Function.identity()));

        return active.stream().map(l -> toListingResponse(l, orgs.get(l.getOrgId()))).toList();
    }

    @Transactional(readOnly = true)
    public List<ListingResponse> listOperatorListings(UUID operatorUserId) {
        OperatorOrg org = operatorOrgRepository.findByOwnerUserId(operatorUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Operator organization not found"));
        return listingRepository.findByOrgIdOrderByCreatedAtDesc(org.getId())
                .stream()
                .map(l -> toListingResponse(l, org))
                .toList();
    }

    @Transactional
    public ListingResponse createOperatorListing(UUID operatorUserId, CreateListingRequest request) {
        OperatorOrg org = operatorOrgRepository.findByOwnerUserId(operatorUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Operator organization not found"));
        if (!org.isVerifiedBadge()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only SAFAR-Verified operators can publish listings");
        }

        String category = request.category().trim().toUpperCase(Locale.ROOT);
        if (!CATEGORIES.contains(category)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported listing category: " + category);
        }

        String orgCategory = org.getCategory() != null ? org.getCategory().trim().toUpperCase(Locale.ROOT) : "";
        boolean categoryPermitted = switch (orgCategory) {
            case "HOTEL" -> "HOTEL".equals(category) || "TOUR".equals(category);
            case "CAB" -> "CAB".equals(category);
            case "BIKE" -> "BIKE".equals(category);
            default -> true;
        };
        if (!categoryPermitted) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Operator organization (" + orgCategory + ") is not permitted to publish " + category + " listings"
            );
        }

        Point point = null;
        if (request.lat() != null && request.lng() != null) {
            point = GEOMETRY_FACTORY.createPoint(new Coordinate(request.lng(), request.lat()));
            point.setSRID(4326);
        }

        Listing listing = new Listing(
                UUID.randomUUID(),
                org.getId(),
                request.title().trim(),
                category,
                request.description(),
                request.pricePaise(),
                request.defaultRouteJson(),
                point,
                true
        );
        listingRepository.save(listing);
        return toListingResponse(listing, org);
    }

    @Transactional
    public CreateBookingResponse createBooking(UUID userIdOrTouristId, CreateBookingRequest request) {
        Listing listing = listingRepository.findById(request.listingId())
                .filter(Listing::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active listing not found"));

        OperatorOrg org = operatorOrgRepository.findById(listing.getOrgId()).orElse(null);

        Optional<TouristInternalView> touristOpt = touristLookupService.findById(userIdOrTouristId);
        if (touristOpt.isEmpty() && request.touristCode() != null && !request.touristCode().isBlank()) {
            touristOpt = touristLookupService.findByCode(request.touristCode().trim());
        }
        if (touristOpt.isPresent() && !"ACTIVE".equalsIgnoreCase(touristOpt.get().status())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Digital Tourist ID is not ACTIVE");
        }

        UUID touristId = touristOpt.map(TouristInternalView::id).orElse(userIdOrTouristId);
        int units = request.units() != null ? request.units() : 1;

        // SEC-9: Compute grossPaise strictly server-side from listings.price_paise * units
        long grossPaise = Math.multiplyExact(listing.getPricePaise(), (long) units);
        CommissionQuote quote = paymentBillingService.quoteCommission(listing.getCategory(), listing.getOrgId(), grossPaise);

        String bookingCode = "BK-2026-" + String.format(Locale.ROOT, "%06d", 100_000 + secureRandom.nextInt(900_000));
        Booking booking = new Booking(
                UUID.randomUUID(),
                bookingCode,
                touristId,
                listing.getOrgId(),
                listing.getId(),
                units,
                grossPaise,
                quote.commissionBps(),
                quote.commissionPaise(),
                quote.gstPaise(),
                quote.tcsPaise(),
                quote.operatorNetPaise(),
                "PENDING_PAYMENT"
        );
        bookingRepository.save(booking);

        PaymentOrderView order = paymentBillingService.createPaymentOrder(
                booking.getId(),
                touristId,
                grossPaise,
                bookingCode
        );

        BookingViewResponse view = toBookingView(booking, listing, org);
        return new CreateBookingResponse(view, order);
    }

    @Transactional
    public VerifyPaymentResponse verifyBookingPayment(UUID userIdOrTouristId,
                                                      UUID bookingId,
                                                      VerifyPaymentRequest request) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
        UUID resolvedTouristId = touristLookupService.findById(userIdOrTouristId)
                .map(TouristInternalView::id)
                .orElse(userIdOrTouristId);
        if (!booking.getTouristId().equals(resolvedTouristId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Booking does not belong to this tourist");
        }

        Listing listing = listingRepository.findById(booking.getListingId()).orElse(null);
        OperatorOrg org = operatorOrgRepository.findById(booking.getOrgId()).orElse(null);
        String category = listing != null ? listing.getCategory() : "HOTEL";

        CommissionQuote quote = new CommissionQuote(
                category,
                booking.getGrossPaise(),
                booking.getCommissionBps(),
                booking.getCommissionPaise(),
                booking.getGstPaise(),
                booking.getTcsPaise(),
                booking.getOperatorNetPaise()
        );

        com.safar.billing.PaymentVerifyResult verifyResult = paymentBillingService.verifyAndCapture(
                booking.getId(),
                booking.getTouristId(),
                booking.getOrgId(),
                quote,
                request.gatewayOrderId().trim(),
                request.gatewayPaymentId().trim(),
                request.gatewaySignature().trim()
        );

        if (verifyResult.verified() && "PENDING_PAYMENT".equalsIgnoreCase(booking.getStatus())) {
            booking.setStatus("CONFIRMED");
            bookingRepository.save(booking);
        }

        return new VerifyPaymentResponse(toBookingView(booking, listing, org), verifyResult);
    }

    @Transactional(readOnly = true)
    public List<BookingViewResponse> listTouristBookings(UUID userIdOrTouristId) {
        UUID touristId = touristLookupService.findById(userIdOrTouristId)
                .map(TouristInternalView::id)
                .orElse(userIdOrTouristId);
        List<Booking> rows = bookingRepository.findByTouristIdOrderByCreatedAtDesc(touristId);
        return mapBookingViews(rows);
    }

    @Transactional(readOnly = true)
    public List<BookingViewResponse> listOperatorBookings(UUID operatorUserId, String statusFilter) {
        OperatorOrg org = operatorOrgRepository.findByOwnerUserId(operatorUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Operator organization not found"));
        List<Booking> rows = bookingRepository.findByOrgIdOrderByCreatedAtDesc(org.getId());
        if (statusFilter != null && !statusFilter.isBlank()) {
            String upper = statusFilter.trim().toUpperCase(Locale.ROOT);
            rows = rows.stream().filter(b -> upper.equalsIgnoreCase(b.getStatus())).toList();
        }
        return mapBookingViews(rows);
    }

    private List<BookingViewResponse> mapBookingViews(List<Booking> rows) {
        Map<UUID, Listing> listings = listingRepository.findAllById(
                rows.stream().map(Booking::getListingId).collect(Collectors.toSet())
        ).stream().collect(Collectors.toMap(Listing::getId, Function.identity()));
        Map<UUID, OperatorOrg> orgs = operatorOrgRepository.findAllById(
                rows.stream().map(Booking::getOrgId).collect(Collectors.toSet())
        ).stream().collect(Collectors.toMap(OperatorOrg::getId, Function.identity()));
        return rows.stream()
                .map(b -> toBookingView(b, listings.get(b.getListingId()), orgs.get(b.getOrgId())))
                .toList();
    }

    private static BookingViewResponse toBookingView(Booking booking, Listing listing, OperatorOrg org) {
        return new BookingViewResponse(
                booking.getId(),
                booking.getBookingCode(),
                booking.getTouristId(),
                booking.getOrgId(),
                org != null ? org.getOrgName() : "SAFAR Verified Operator",
                booking.getListingId(),
                listing != null ? listing.getTitle() : "SAFAR Service",
                listing != null ? listing.getCategory() : "HOTEL",
                booking.getTripId(),
                booking.getUnits(),
                booking.getGrossPaise(),
                booking.getCommissionBps(),
                booking.getCommissionPaise(),
                booking.getGstPaise(),
                booking.getTcsPaise(),
                booking.getOperatorNetPaise(),
                booking.getStatus(),
                booking.getCreatedAt()
        );
    }

    private static ListingResponse toListingResponse(Listing l, OperatorOrg org) {
        Double lat = l.getLocation() != null ? l.getLocation().getY() : null;
        Double lng = l.getLocation() != null ? l.getLocation().getX() : null;
        return new ListingResponse(
                l.getId(),
                l.getOrgId(),
                org != null ? org.getOrgName() : "SAFAR Verified Operator",
                org != null ? org.getCity() : "Shillong",
                org == null || org.isVerifiedBadge(),
                l.getTitle(),
                l.getCategory(),
                l.getDescription(),
                l.getPricePaise(),
                l.getDefaultRouteJson(),
                lat,
                lng,
                l.isActive(),
                l.getCreatedAt()
        );
    }
}

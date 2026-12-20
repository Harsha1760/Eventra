package com.eventra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.eventra.dto.BookingRequest;
import com.eventra.dto.BookingResponse;
import com.eventra.dto.BulkSeatCreationRequest;
import com.eventra.entity.Event;
import com.eventra.entity.Seat;
import com.eventra.entity.User;
import com.eventra.entity.Venue;
import com.eventra.repository.BookingRepository;
import com.eventra.repository.BookingSeatRepository;
import com.eventra.repository.EventRepository;
import com.eventra.repository.SeatRepository;
import com.eventra.repository.UserRepository;
import com.eventra.repository.VenueRepository;
import com.eventra.security.JwtService;
import com.eventra.security.UserPrincipal;
import com.eventra.service.BookingService;
import com.eventra.service.EventService;
import com.eventra.service.SeatService;
import com.eventra.service.UserService;
import com.eventra.service.VenueService;

import jakarta.servlet.Filter;

@SpringBootTest
@ActiveProfiles("test")
class BookingLifecycleAndConcurrencyTests {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private Filter springSecurityFilterChain;

    @Autowired
    private UserService userService;

    @Autowired
    private VenueService venueService;

    @Autowired
    private SeatService seatService;

    @Autowired
    private EventService eventService;

    @Autowired
    private BookingService bookingService;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private BookingSeatRepository bookingSeatRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private SeatRepository seatRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private VenueRepository venueRepository;

    @Autowired
    private UserRepository userRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        bookingSeatRepository.deleteAll();
        bookingRepository.deleteAll();
        seatRepository.deleteAll();
        eventRepository.deleteAll();
        venueRepository.deleteAll();
        userRepository.deleteAll();

        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(springSecurityFilterChain)
                .build();
    }

    private UserPrincipal toPrincipal(User u) {
        return new UserPrincipal(u.getId(), u.getEmail(), u.getPassword(), u.getRole());
    }

    private User createTestUser(String name, String email, String role) {
        User u = new User();
        u.setName(name);
        u.setEmail(email);
        u.setPassword("Password123!");
        User saved = userService.registerUser(u);
        if ("ADMIN".equals(role)) {
            saved.setRole("ADMIN");
            saved = userRepository.save(saved);
        }
        return saved;
    }

    private Venue createTestVenue(String name) {
        Venue v = new Venue();
        v.setName(name);
        v.setLocation("Test District");
        v.setCapacity(100);
        return venueService.createVenue(v);
    }

    private Event createTestEvent(String name, Venue venue) {
        Event e = new Event();
        e.setName(name);
        e.setDescription("Integration test event");
        e.setArtist("Test Ensemble");
        e.setCategory("Music & Concerts");
        e.setEventDate(LocalDate.now().plusDays(14));
        e.setStartTime(LocalTime.of(19, 30));
        e.setEndTime(LocalTime.of(22, 0));
        e.setStatus("OPEN");
        e.setVenue(venue);
        return eventService.createEvent(e);
    }

    @Test
    void testCompleteBookingLifecycle_CreateBookCancelAndRebook() {
        User attendee = createTestUser("Alice Test", "alice@example.com", "USER");
        UserPrincipal principal = toPrincipal(attendee);

        Venue venue = createTestVenue("Lifecycle Hall");
        List<Seat> seats = seatService.createSeatsBulk(
                new BulkSeatCreationRequest(venue.getId(), "VIP", "A", "A", 4, 1250.0));
        Event event = createTestEvent("Symphony Night", venue);

        // 1. Seats initially available
        List<Seat> availableBefore = seatRepository.findAvailableSeatsByVenueIdAndEventId(venue.getId(), event.getId());
        assertEquals(4, availableBefore.size());

        // 2. Book A1 and A2; verify server-side price calculation (2 * 1250.0 = 2500.0)
        BookingRequest req = new BookingRequest();
        req.setEventId(event.getId());
        req.setSeatIds(List.of(seats.get(0).getId(), seats.get(1).getId()));

        BookingResponse created = bookingService.createBooking(req, principal);
        assertNotNull(created.getBookingId());
        assertEquals("CONFIRMED", created.getStatus());
        assertEquals(2500.0, created.getTotalAmount(), 0.001);
        assertEquals(2, created.getSeatIds().size());

        // 3. Booked seats become unavailable; remaining 2 seats stay available
        assertTrue(bookingService.isSeatBooked(seats.get(0).getId(), event.getId()));
        assertTrue(bookingService.isSeatBooked(seats.get(1).getId(), event.getId()));
        assertFalse(bookingService.isSeatBooked(seats.get(2).getId(), event.getId()));
        assertEquals(2, seatRepository.countAvailableSeatsByVenueIdAndEventId(venue.getId(), event.getId()));

        // 4. Booking appears in user's history
        List<BookingResponse> history = bookingService.getBookingsByUserId(attendee.getId(), principal);
        assertEquals(1, history.size());
        assertEquals(created.getBookingId(), history.get(0).getBookingId());

        // 5. Duplicate booking rejection while CONFIRMED
        BookingRequest dupReq = new BookingRequest();
        dupReq.setEventId(event.getId());
        dupReq.setSeatIds(List.of(seats.get(0).getId()));
        assertThrows(IllegalStateException.class, () -> bookingService.createBooking(dupReq, principal));

        // 6. Cancel booking -> seats become available again
        BookingResponse cancelled = bookingService.cancelBooking(created.getBookingId(), principal);
        assertEquals("CANCELLED", cancelled.getStatus());
        assertFalse(bookingService.isSeatBooked(seats.get(0).getId(), event.getId()));
        assertEquals(4, seatRepository.countAvailableSeatsByVenueIdAndEventId(venue.getId(), event.getId()));

        // 7. Rebook the cancelled seat
        BookingResponse rebooked = bookingService.createBooking(dupReq, principal);
        assertEquals("CONFIRMED", rebooked.getStatus());
        assertEquals(1250.0, rebooked.getTotalAmount(), 0.001);
    }

    @Test
    void testConcurrentBookingSameSeat_ExactlyOneSucceeds() throws Exception {
        User user1 = createTestUser("Concurrent One", "c1@example.com", "USER");
        User user2 = createTestUser("Concurrent Two", "c2@example.com", "USER");

        Venue venue = createTestVenue("Concurrency Arena");
        List<Seat> seats = seatService.createSeatsBulk(
                new BulkSeatCreationRequest(venue.getId(), "PREMIUM", "B", "B", 2, 800.0));
        Event event = createTestEvent("Concurrent Show", venue);
        Long targetSeatId = seats.get(0).getId();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<BookingResponse> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());

        Runnable task1 = () -> {
            readyLatch.countDown();
            try {
                startLatch.await(5, TimeUnit.SECONDS);
                BookingRequest r = new BookingRequest();
                r.setEventId(event.getId());
                r.setSeatIds(List.of(targetSeatId));
                successes.add(bookingService.createBooking(r, toPrincipal(user1)));
            } catch (Throwable t) {
                failures.add(t);
            }
        };

        Runnable task2 = () -> {
            readyLatch.countDown();
            try {
                startLatch.await(5, TimeUnit.SECONDS);
                BookingRequest r = new BookingRequest();
                r.setEventId(event.getId());
                r.setSeatIds(List.of(targetSeatId));
                successes.add(bookingService.createBooking(r, toPrincipal(user2)));
            } catch (Throwable t) {
                failures.add(t);
            }
        };

        Future<?> f1 = executor.submit(task1);
        Future<?> f2 = executor.submit(task2);
        assertTrue(readyLatch.await(5, TimeUnit.SECONDS));
        startLatch.countDown();

        f1.get(10, TimeUnit.SECONDS);
        f2.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertEquals(1, successes.size(), "Exactly one concurrent booking must succeed");
        assertEquals(1, failures.size(), "Exactly one concurrent booking must be rejected");
        assertTrue(failures.get(0) instanceof IllegalStateException,
                "Rejected request should fail with IllegalStateException, got: " + failures.get(0));
        assertEquals(1, bookingRepository.count(), "Only one Booking row should exist");
    }

    @Test
    void testInvalidCombinationsAndRollbackOnFailure() {
        User attendee = createTestUser("Rollback User", "rollback@example.com", "USER");
        UserPrincipal principal = toPrincipal(attendee);

        Venue venueA = createTestVenue("Venue A");
        Venue venueB = createTestVenue("Venue B");
        List<Seat> seatsA = seatService.createSeatsBulk(
                new BulkSeatCreationRequest(venueA.getId(), "STANDARD", "C", "C", 2, 500.0));
        List<Seat> seatsB = seatService.createSeatsBulk(
                new BulkSeatCreationRequest(venueB.getId(), "STANDARD", "D", "D", 1, 500.0));
        Event eventA = createTestEvent("Event A", venueA);

        // 1. Seat from another venue -> IllegalArgumentException & full rollback
        BookingRequest wrongVenueReq = new BookingRequest();
        wrongVenueReq.setEventId(eventA.getId());
        wrongVenueReq.setSeatIds(List.of(seatsA.get(0).getId(), seatsB.get(0).getId()));
        assertThrows(IllegalArgumentException.class, () -> bookingService.createBooking(wrongVenueReq, principal));
        assertEquals(0, bookingRepository.count());
        assertEquals(0, bookingSeatRepository.count());

        // 2. Non-existent seat -> NoSuchElementException
        BookingRequest missingSeatReq = new BookingRequest();
        missingSeatReq.setEventId(eventA.getId());
        missingSeatReq.setSeatIds(List.of(999999L));
        assertThrows(NoSuchElementException.class, () -> bookingService.createBooking(missingSeatReq, principal));

        // 3. Non-existent event -> NoSuchElementException
        BookingRequest missingEventReq = new BookingRequest();
        missingEventReq.setEventId(999999L);
        missingEventReq.setSeatIds(List.of(seatsA.get(0).getId()));
        assertThrows(NoSuchElementException.class, () -> bookingService.createBooking(missingEventReq, principal));

        // 4. Partial conflict rollback: book seat 0 first, then attempt [seat 1, seat 0]
        BookingRequest firstReq = new BookingRequest();
        firstReq.setEventId(eventA.getId());
        firstReq.setSeatIds(List.of(seatsA.get(0).getId()));
        bookingService.createBooking(firstReq, principal);

        BookingRequest conflictBatchReq = new BookingRequest();
        conflictBatchReq.setEventId(eventA.getId());
        conflictBatchReq.setSeatIds(List.of(seatsA.get(1).getId(), seatsA.get(0).getId()));
        assertThrows(IllegalStateException.class, () -> bookingService.createBooking(conflictBatchReq, principal));

        // Seat 1 must remain unbooked because the failed transaction rolled back
        assertFalse(bookingService.isSeatBooked(seatsA.get(1).getId(), eventA.getId()));
        assertEquals(1, bookingRepository.count());
    }

    @Test
    void testOwnershipValidationAndRbacEnforcement() throws Exception {
        User owner = createTestUser("Owner User", "owner@example.com", "USER");
        User other = createTestUser("Other User", "other@example.com", "USER");
        User admin = createTestUser("Admin User", "admin@example.com", "ADMIN");

        // Attempting to self-assign ADMIN on registration must still assign USER
        User attemptedAdmin = new User();
        attemptedAdmin.setName("Sneaky User");
        attemptedAdmin.setEmail("sneaky@example.com");
        attemptedAdmin.setPassword("Password123!");
        attemptedAdmin.setRole("ADMIN");
        User registered = userService.registerUser(attemptedAdmin);
        assertEquals("USER", registered.getRole());

        Venue venue = createTestVenue("RBAC Venue");
        List<Seat> seats = seatService.createSeatsBulk(
                new BulkSeatCreationRequest(venue.getId(), "VIP", "E", "E", 1, 1000.0));
        Event event = createTestEvent("RBAC Event", venue);

        BookingRequest req = new BookingRequest();
        req.setEventId(event.getId());
        req.setSeatIds(List.of(seats.get(0).getId()));
        BookingResponse booking = bookingService.createBooking(req, toPrincipal(owner));

        // Another normal user cannot view or cancel owner's booking
        UserPrincipal otherPrincipal = toPrincipal(other);
        assertThrows(AccessDeniedException.class,
                () -> bookingService.getBookingsByUserId(owner.getId(), otherPrincipal));
        assertThrows(AccessDeniedException.class,
                () -> bookingService.cancelBooking(booking.getBookingId(), otherPrincipal));

        // Admin can view owner's bookings
        List<BookingResponse> adminView = bookingService.getBookingsByUserId(owner.getId(), toPrincipal(admin));
        assertEquals(1, adminView.size());

        // HTTP RBAC check: regular user gets 403 Forbidden on admin endpoints
        String userToken = jwtService.generateToken(other.getEmail(), "USER", other.getId());
        String adminToken = jwtService.generateToken(admin.getEmail(), "ADMIN", admin.getId());

        mockMvc.perform(get("/api/users")
                .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/bookings")
                .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/venues")
                .header("Authorization", "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Blocked Venue\",\"location\":\"City\",\"capacity\":100}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/users")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }
}

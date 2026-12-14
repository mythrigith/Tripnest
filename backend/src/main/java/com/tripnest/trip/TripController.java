package com.tripnest.trip;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.tripnest.destination.DestinationRepository;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trips")
public class TripController {

    private static final BigDecimal MAX_BUDGET = new BigDecimal("9999999999.99");

    private static final String SELECT_TRIPS =
            "SELECT id, destination_id, title, start_date, end_date, budget FROM trips";

    private static final RowMapper<TripResponse> TRIP_ROW_MAPPER = (row, rowNumber) ->
            new TripResponse(
                    row.getLong("id"),
                    row.getLong("destination_id"),
                    row.getString("title"),
                    row.getObject("start_date", LocalDate.class),
                    row.getObject("end_date", LocalDate.class),
                    row.getBigDecimal("budget")
            );

    private final JdbcTemplate jdbcTemplate;
    private final DestinationRepository destinationRepository;

    public TripController(JdbcTemplate jdbcTemplate,
                          DestinationRepository destinationRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.destinationRepository = destinationRepository;
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> createTrip(
            @RequestBody TripRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        String title = request.title() == null ? "" : request.title().strip();
        var validationError = validateTrip(request, title);
        if (validationError.isPresent()) {
            return validationError.get();
        }

        long userId = Long.parseLong(jwt.getSubject());
        GeneratedKeyHolder keys = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    """
                    INSERT INTO trips
                        (user_id, destination_id, title, start_date, end_date, budget)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS
            );

            statement.setLong(1, userId);
            statement.setLong(2, request.destinationId());
            statement.setString(3, title);
            statement.setObject(4, request.startDate());
            statement.setObject(5, request.endDate());
            statement.setBigDecimal(6, request.budget());
            return statement;
        }, keys);

        Number tripId = keys.getKey();
        if (tripId == null) {
            throw new IllegalStateException("MySQL did not return the new trip ID.");
        }

        TripResponse trip = new TripResponse(
                tripId.longValue(),
                request.destinationId(),
                title,
                request.startDate(),
                request.endDate(),
                request.budget()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(trip);
    }

    @GetMapping
    public List<TripResponse> listTrips(@AuthenticationPrincipal Jwt jwt) {
        long userId = Long.parseLong(jwt.getSubject());

        return jdbcTemplate.query(
                SELECT_TRIPS + " WHERE user_id = ? ORDER BY start_date, id",
                TRIP_ROW_MAPPER,
                userId
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<TripResponse> getTrip(
            @PathVariable("id") long id,
            @AuthenticationPrincipal Jwt jwt) {

        long userId = Long.parseLong(jwt.getSubject());
        return ResponseEntity.of(findOwnedTrip(id, userId));
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<?> updateTrip(
            @PathVariable("id") long id,
            @RequestBody TripRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        long userId = Long.parseLong(jwt.getSubject());

        List<Long> ownedTripIds = jdbcTemplate.queryForList(
                "SELECT id FROM trips WHERE id = ? AND user_id = ? FOR UPDATE",
                Long.class,
                id,
                userId
        );

        if (ownedTripIds.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        String title = request.title() == null ? "" : request.title().strip();
        var validationError = validateTrip(request, title);
        if (validationError.isPresent()) {
            return validationError.get();
        }

        Long outsideDateRange = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM itinerary_items
                WHERE trip_id = ? AND (activity_date < ? OR activity_date > ?)
                """,
                Long.class,
                id,
                request.startDate(),
                request.endDate()
        );

        if (outsideDateRange != null && outsideDateRange > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message",
                            "Move or remove activities outside the new trip dates first."));
        }

        jdbcTemplate.update(
                """
                UPDATE trips
                SET destination_id = ?, title = ?, start_date = ?, end_date = ?, budget = ?
                WHERE id = ? AND user_id = ?
                """,
                request.destinationId(),
                title,
                request.startDate(),
                request.endDate(),
                request.budget(),
                id,
                userId
        );

        return ResponseEntity.of(findOwnedTrip(id, userId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTrip(
            @PathVariable("id") long id,
            @AuthenticationPrincipal Jwt jwt) {

        long userId = Long.parseLong(jwt.getSubject());

        int deleted = jdbcTemplate.update(
                "DELETE FROM trips WHERE id = ? AND user_id = ?",
                id,
                userId
        );

        if (deleted == 0) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.noContent().build();
    }

    private Optional<TripResponse> findOwnedTrip(long id, long userId) {
        return jdbcTemplate.query(
                SELECT_TRIPS + " WHERE id = ? AND user_id = ?",
                TRIP_ROW_MAPPER,
                id,
                userId
        ).stream().findFirst();
    }

    private Optional<ResponseEntity<Map<String, String>>> validateTrip(
            TripRequest request, String title) {

        if (request.destinationId() == null || request.destinationId() <= 0) {
            return Optional.of(ResponseEntity.badRequest()
                    .body(Map.of("message", "Choose a destination.")));
        }

        if (title.isBlank() || title.length() > 150) {
            return Optional.of(ResponseEntity.badRequest()
                    .body(Map.of("message", "Enter a title of 1 to 150 characters.")));
        }

        if (request.startDate() == null || request.endDate() == null
                || request.endDate().isBefore(request.startDate())) {
            return Optional.of(ResponseEntity.badRequest()
                    .body(Map.of("message",
                            "Enter both dates. The end date must be on or after the start date.")));
        }

        BigDecimal budget = request.budget();
        if (budget == null || budget.signum() < 0 || budget.compareTo(MAX_BUDGET) > 0
                || budget.stripTrailingZeros().scale() > 2) {
            return Optional.of(ResponseEntity.badRequest()
                    .body(Map.of("message",
                            "Enter a budget from 0 to 9999999999.99 with at most two decimal places.")));
        }

        if (!destinationRepository.existsById(request.destinationId())) {
            return Optional.of(ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "Destination not found.")));
        }

        return Optional.empty();
    }

    public record TripResponse(
            long id,
            long destinationId,
            String title,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal budget
    ) {
    }
}
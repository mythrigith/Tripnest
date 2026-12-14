package com.tripnest.itinerary;

import java.sql.Statement;
import java.sql.Time;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/trips/{tripId}/itinerary")
public class ItineraryController {

    private final JdbcTemplate jdbcTemplate;

    public ItineraryController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    @Transactional
    public List<Activity> list(
            @PathVariable("tripId") long tripId,
            @AuthenticationPrincipal Jwt jwt) {

        lockOwnedTrip(tripId, jwt);

        return jdbcTemplate.query(
                """
                SELECT id, activity_date, activity_time, title, notes
                FROM itinerary_items
                WHERE trip_id = ?
                ORDER BY activity_date, activity_time IS NULL, activity_time, id
                """,
                (row, rowNumber) -> {
                    Time time = row.getTime("activity_time");
                    return new Activity(
                            row.getLong("id"),
                            row.getObject("activity_date", LocalDate.class),
                            time == null ? null : time.toLocalTime(),
                            row.getString("title"),
                            row.getString("notes"));
                },
                tripId);
    }

    @PostMapping
    @Transactional
    public ResponseEntity<Activity> add(
            @PathVariable("tripId") long tripId,
            @RequestBody ActivityRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        TripDates dates = lockOwnedTrip(tripId, jwt);
        String title = validate(request, dates);
        GeneratedKeyHolder keys = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            var statement = connection.prepareStatement(
                    """
                    INSERT INTO itinerary_items
                        (trip_id, activity_date, activity_time, title, notes)
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, tripId);
            statement.setObject(2, request.activityDate());
            statement.setObject(3, sqlTime(request.activityTime()), Types.TIME);
            statement.setString(4, title);
            statement.setString(5, request.notes());
            return statement;
        }, keys);

        Number id = keys.getKey();
        if (id == null) {
            throw new IllegalStateException("MySQL did not return the activity ID.");
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(toActivity(id.longValue(), request, title));
    }

    @PutMapping("/{itemId}")
    @Transactional
    public Activity edit(
            @PathVariable("tripId") long tripId,
            @PathVariable("itemId") long itemId,
            @RequestBody ActivityRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        TripDates dates = lockOwnedTrip(tripId, jwt);
        List<Long> itemIds = jdbcTemplate.queryForList(
                "SELECT id FROM itinerary_items WHERE id = ? AND trip_id = ?",
                Long.class, itemId, tripId);
        if (itemIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Activity not found.");
        }

        String title = validate(request, dates);
        jdbcTemplate.update(
                """
                UPDATE itinerary_items
                SET activity_date = ?, activity_time = ?, title = ?, notes = ?
                WHERE id = ? AND trip_id = ?
                """,
                new Object[]{
                    request.activityDate(), sqlTime(request.activityTime()),
                    title, request.notes(), itemId, tripId
                },
                new int[]{
                    Types.DATE, Types.TIME, Types.VARCHAR, Types.VARCHAR,
                    Types.BIGINT, Types.BIGINT
                });

        return toActivity(itemId, request, title);
    }

    @DeleteMapping("/{itemId}")
    @Transactional
    public ResponseEntity<Void> delete(
            @PathVariable("tripId") long tripId,
            @PathVariable("itemId") long itemId,
            @AuthenticationPrincipal Jwt jwt) {

        lockOwnedTrip(tripId, jwt);
        int deleted = jdbcTemplate.update(
                "DELETE FROM itinerary_items WHERE id = ? AND trip_id = ?",
                itemId, tripId);

        if (deleted == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Activity not found.");
        }

        return ResponseEntity.noContent().build();
    }

    private TripDates lockOwnedTrip(long tripId, Jwt jwt) {
        long userId = Long.parseLong(jwt.getSubject());

        return jdbcTemplate.query(
                """
                SELECT start_date, end_date
                FROM trips
                WHERE id = ? AND user_id = ?
                FOR UPDATE
                """,
                (row, rowNumber) -> new TripDates(
                        row.getObject("start_date", LocalDate.class),
                        row.getObject("end_date", LocalDate.class)),
                tripId, userId)
                .stream()
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Trip not found."));
    }

    private String validate(ActivityRequest request, TripDates dates) {
        LocalDate date = request.activityDate();
        if (date == null || date.isBefore(dates.start()) || date.isAfter(dates.end())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "The activity must fall within the trip dates.");
        }

        String title = request.title() == null ? "" : request.title().strip();
        if (title.isBlank() || title.length() > 150) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Enter a title of 1 to 150 characters.");
        }

        if (request.notes() != null && request.notes().length() > 500) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Notes cannot exceed 500 characters.");
        }

        if (request.activityTime() != null && request.activityTime().getNano() != 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Use a time without fractional seconds.");
        }

        return title;
    }

    private Time sqlTime(LocalTime time) {
        return time == null ? null : Time.valueOf(time);
    }

    private Activity toActivity(long id, ActivityRequest request, String title) {
        return new Activity(
                id, request.activityDate(), request.activityTime(), title, request.notes());
    }

    public record ActivityRequest(
            LocalDate activityDate, LocalTime activityTime, String title, String notes) {
    }

    public record Activity(
            long id, LocalDate activityDate, LocalTime activityTime, String title, String notes) {
    }

    private record TripDates(LocalDate start, LocalDate end) {
    }
}
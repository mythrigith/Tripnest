package com.tripnest.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.tripnest.destination.DestinationRepository;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;

class TripControllerTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final DestinationRepository destinations = mock(DestinationRepository.class);
    private final TripController controller = new TripController(jdbcTemplate, destinations);

    @Test
    void rejectsTripWhenEndDateIsBeforeStartDate() {
        TripRequest request = new TripRequest(
                1L,
                "Jaipur Test",
                LocalDate.of(2027, 1, 18),
                LocalDate.of(2027, 1, 16),
                new BigDecimal("12000.00")
        );

        var response = controller.createTrip(request, mock(Jwt.class));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verifyNoInteractions(jdbcTemplate, destinations);
    }

    @Test
    void returnsNotFoundWhenDeleteMatchesNoTripForSignedInUser() {
        Jwt jwt = mock(Jwt.class);
        when(jwt.getSubject()).thenReturn("2");

        String sql = "DELETE FROM trips WHERE id = ? AND user_id = ?";
        when(jdbcTemplate.update(sql, 1L, 2L)).thenReturn(0);

        var response = controller.deleteTrip(1L, jwt);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        verify(jdbcTemplate).update(sql, 1L, 2L);
    }
}
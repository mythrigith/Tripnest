package com.tripnest.itinerary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

class ItineraryControllerTest {

    @Test
    void rejectsActivityAfterTripEndDate() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        ItineraryController controller = new ItineraryController(jdbcTemplate);

        Jwt jwt = mock(Jwt.class);
        when(jwt.getSubject()).thenReturn("2");

        ResultSet tripRow = mock(ResultSet.class);
        when(tripRow.getObject("start_date", LocalDate.class))
                .thenReturn(LocalDate.of(2027, 1, 16));
        when(tripRow.getObject("end_date", LocalDate.class))
                .thenReturn(LocalDate.of(2027, 1, 18));

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<Object>>any(),
                eq(1L),
                eq(2L)
        )).thenAnswer(invocation -> {
            RowMapper<Object> mapper = invocation.getArgument(1);
            return List.of(mapper.mapRow(tripRow, 0));
        });

        var request = new ItineraryController.ActivityRequest(
                LocalDate.of(2027, 1, 19),
                null,
                "Visit Amber Fort",
                null
        );

        var error = assertThrows(
                ResponseStatusException.class,
                () -> controller.add(1L, request, jwt)
        );

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }
}
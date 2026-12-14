package com.tripnest.weather;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonProperty;

import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class WeatherService {

    private final RestClient client;

    public WeatherService() {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(3000);
        requestFactory.setReadTimeout(5000);

        this.client = RestClient.builder()
                .baseUrl("https://api.open-meteo.com")
                .requestFactory(requestFactory)
                .build();
    }

    public CurrentWeather getCurrentWeather(
            BigDecimal latitude, BigDecimal longitude) {

        OpenMeteoResponse response;
        try {
            response = client.get()
                    .uri(builder -> builder
                            .path("/v1/forecast")
                            .queryParam("latitude", latitude)
                            .queryParam("longitude", longitude)
                            .queryParam("current",
                                    "temperature_2m,relative_humidity_2m,weather_code")
                            .queryParam("timezone", "auto")
                            .build())
                    .retrieve()
                    .body(OpenMeteoResponse.class);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "Could not fetch current weather.", exception);
        }

        if (response == null || response.current() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "Open-Meteo returned no current weather.");
        }

        return response.current();
    }

    public record OpenMeteoResponse(CurrentWeather current) {
    }

    public record CurrentWeather(
            String time,
            @JsonProperty("temperature_2m") BigDecimal temperature,
            @JsonProperty("relative_humidity_2m") Integer humidity,
            @JsonProperty("weather_code") Integer weatherCode
    ) {
    }
}
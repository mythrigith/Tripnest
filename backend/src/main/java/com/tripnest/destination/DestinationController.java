package com.tripnest.destination;

import java.util.List;

import com.tripnest.weather.WeatherService;
import com.tripnest.weather.WeatherService.CurrentWeather;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/destinations")
public class DestinationController {

    private final DestinationRepository destinationRepository;
    private final WeatherService weatherService;

    public DestinationController(
            DestinationRepository destinationRepository,
            WeatherService weatherService) {
        this.destinationRepository = destinationRepository;
        this.weatherService = weatherService;
    }

    @GetMapping
    public List<Destination> getDestinations() {
        return destinationRepository.findAllByOrderByNameAsc();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Destination> getDestinationById(
            @PathVariable("id") Long id) {
        return ResponseEntity.of(destinationRepository.findById(id));
    }

    @GetMapping("/{id}/weather")
    public CurrentWeather getDestinationWeather(@PathVariable("id") Long id) {
        Destination destination = destinationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        return weatherService.getCurrentWeather(
                destination.getLatitude(),
                destination.getLongitude());
    }
}
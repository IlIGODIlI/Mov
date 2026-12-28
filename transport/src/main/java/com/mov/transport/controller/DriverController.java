package com.mov.transport.controller;

import com.mov.transport.model.BusLocation;
import com.mov.transport.model.DriverRoute;
import com.mov.transport.model.DriverTrip;
import com.mov.transport.repository.BusLocationRepository;
import com.mov.transport.repository.DriverRouteRepository;
import com.mov.transport.repository.DriverTripRepository;
import com.mov.transport.service.EtaService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/driver")
@Transactional
public class DriverController {

    public record Position(@NotBlank String routeCode,
                           @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
                           @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude) {}

    private final DriverTripRepository trips;
    private final DriverRouteRepository driverRoutes;
    private final BusLocationRepository locations;
    private final EtaService eta;

    public DriverController(DriverTripRepository trips, DriverRouteRepository driverRoutes,
                            BusLocationRepository locations, EtaService eta) {
        this.trips = trips;
        this.driverRoutes = driverRoutes;
        this.locations = locations;
        this.eta = eta;
    }

    /** The route always comes from the assignment, never from what the client claims. */
    private String assignedRoute(Authentication driver) {
        DriverRoute route = driverRoutes.findByDriverEmail(driver.getName());
        if (route == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No route is assigned to you yet");
        }
        return route.getRouteCode();
    }

    @GetMapping("/myRoute")
    public Map<String, String> myRoute(Authentication driver) {
        return Map.of("routeCode", assignedRoute(driver));
    }

    @PostMapping("/startTrip")
    public String startTrip(Authentication driver) {
        String routeCode = assignedRoute(driver);
        trips.endActive(driver.getName());
        DriverTrip trip = new DriverTrip();
        trip.setDriverEmail(driver.getName());
        trip.setRouteCode(routeCode);
        trip.setActive(true);
        trips.save(trip);
        return "Trip started on " + routeCode;
    }

    @PostMapping("/endTrip")
    public String endTrip(Authentication driver) {
        trips.endActive(driver.getName());
        return "Trip ended";
    }

    @PostMapping("/updateLocation")
    public String updateLocation(Authentication driver, @Valid @RequestBody Position position) {
        String routeCode = assignedRoute(driver);
        if (!routeCode.equalsIgnoreCase(position.routeCode())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You aren't assigned to that route");
        }
        BusLocation bus = locations.findByRouteCode(routeCode);
        if (bus == null) {
            bus = new BusLocation();
            bus.setRouteCode(routeCode);
        }
        eta.move(bus, position.latitude(), position.longitude(), Instant.now());
        locations.save(bus);
        return "Location updated";
    }
}

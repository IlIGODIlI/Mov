package com.mov.transport.controller;

import com.mov.transport.model.BusLocation;
import com.mov.transport.model.DriverTrip;
import com.mov.transport.model.Route;
import com.mov.transport.model.StudentRoute;
import com.mov.transport.repository.BusLocationRepository;
import com.mov.transport.repository.DriverTripRepository;
import com.mov.transport.repository.RouteRepository;
import com.mov.transport.repository.StudentRouteRepository;
import com.mov.transport.service.EtaService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/student")
public class StudentController {

    private final StudentRouteRepository studentRoutes;
    private final BusLocationRepository locations;
    private final DriverTripRepository trips;
    private final RouteRepository routes;
    private final EtaService eta;

    public StudentController(StudentRouteRepository studentRoutes, BusLocationRepository locations,
                             DriverTripRepository trips, RouteRepository routes, EtaService eta) {
        this.studentRoutes = studentRoutes;
        this.locations = locations;
        this.trips = trips;
        this.routes = routes;
        this.eta = eta;
    }

    /** Where a bus is, and who drives it, is only visible to students on that route. */
    private void requireMember(Authentication student, String routeCode) {
        StudentRoute membership = studentRoutes.findByStudentEmail(student.getName());
        if (membership == null || !membership.getRouteCode().equals(routeCode)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You aren't on that route");
        }
    }

    @PostMapping("/joinRoute")
    public String joinRoute(Authentication student, @RequestBody Map<String, String> body) {
        String routeCode = body.get("routeCode");
        if (routeCode == null || routes.findByRouteCode(routeCode) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Route not found");
        }
        StudentRoute membership = studentRoutes.findByStudentEmail(student.getName());
        if (membership == null) {
            membership = new StudentRoute();
            membership.setStudentEmail(student.getName());
        }
        membership.setRouteCode(routeCode);
        studentRoutes.save(membership);
        return "Successfully joined route";
    }

    @GetMapping("/myRoute")
    public StudentRoute myRoute(Authentication student) {
        return studentRoutes.findByStudentEmail(student.getName());
    }

    @GetMapping("/busLocation/{routeCode}")
    public BusLocation busLocation(Authentication student, @PathVariable String routeCode) {
        requireMember(student, routeCode);
        return locations.findByRouteCode(routeCode);
    }

    @GetMapping("/eta/{routeCode}")
    public EtaService.Eta eta(Authentication student, @PathVariable String routeCode) {
        requireMember(student, routeCode);
        return eta.estimate(locations.findByRouteCode(routeCode), routes.findByRouteCode(routeCode), Instant.now());
    }

    @GetMapping("/routeDetails/{routeCode}")
    public Map<String, Object> routeDetails(Authentication student, @PathVariable String routeCode) {
        requireMember(student, routeCode);
        DriverTrip trip = trips.findFirstByRouteCodeAndActiveTrue(routeCode);
        Route route = routes.findByRouteCode(routeCode);
        return Map.of(
                "studentCount", studentRoutes.countByRouteCode(routeCode),
                "driverEmail", trip != null ? trip.getDriverEmail() : "No active driver",
                "startLat", route != null ? route.getStartLat() : 0,
                "startLng", route != null ? route.getStartLng() : 0,
                "endLat", route != null ? route.getEndLat() : 0,
                "endLng", route != null ? route.getEndLng() : 0);
    }
}

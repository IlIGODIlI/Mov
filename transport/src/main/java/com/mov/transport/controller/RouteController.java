package com.mov.transport.controller;

import com.mov.transport.model.BusLocation;
import com.mov.transport.model.DriverRoute;
import com.mov.transport.model.Route;
import com.mov.transport.model.StudentRoute;
import com.mov.transport.model.User;
import com.mov.transport.repository.BusLocationRepository;
import com.mov.transport.repository.DriverRouteRepository;
import com.mov.transport.repository.RouteRepository;
import com.mov.transport.repository.StudentRouteRepository;
import com.mov.transport.repository.UserRepository;
import com.mov.transport.service.RouteService;
import com.mov.transport.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
public class RouteController {

    @Autowired
    private RouteRepository routeRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private StudentRouteRepository studentRouteRepository;

    @Autowired
    private DriverRouteRepository driverRouteRepository;

    @GetMapping("/allRoutes")
    public List<Route> getAllRoutes() {
        return routeRepository.findAll();
    }

    @Autowired
    private RouteService routeService;

    @PostMapping("/createRoute")
    public Route createRoute(@RequestBody Map<String, String> body, Authentication admin) {
        Route route = new Route();
        route.setRouteName(body.get("routeName"));
        route.setCreatedBy(admin.getName());
        String code = routeService.generateRouteCode();
        route.setRouteCode(code);
        return routeRepository.save(route);
    }

    @Autowired
    private BusLocationRepository busLocationRepository;

    @GetMapping("/allLocations")
    public List<BusLocation> getAllLocations() {
        return busLocationRepository.findAll();
    }

    @PostMapping("/assignRoute")
    public String assignRoute(@RequestBody Map<String, String> data) {
        String email = data.get("email");
        String routeCode = data.get("routeCode");

        User user = email == null ? null : userRepository.findByEmail(UserService.normalise(email));
        if (user == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        if (routeCode == null || routeRepository.findByRouteCode(routeCode) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Route not found");
        }

        if (user.getRole().equalsIgnoreCase("STUDENT")) {
            StudentRoute sr = studentRouteRepository.findByStudentEmail(user.getEmail());
            if (sr == null) sr = new StudentRoute();
            sr.setStudentEmail(user.getEmail());
            sr.setRouteCode(routeCode);
            studentRouteRepository.save(sr);
            return "Route " + routeCode + " assigned to student " + email;
        } else if (user.getRole().equalsIgnoreCase("DRIVER")) {
            DriverRoute dr = driverRouteRepository.findByDriverEmail(user.getEmail());
            if (dr == null) dr = new DriverRoute();
            dr.setDriverEmail(user.getEmail());
            dr.setRouteCode(routeCode);
            driverRouteRepository.save(dr);
            return "Route " + routeCode + " assigned to driver " + email;
        }

        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only students and drivers can be assigned");
    }

    @PutMapping("/updateRoutePosition")
    public String updateRoutePosition(@RequestBody Map<String, String> data) {
        String routeCode = data.get("routeCode");
        
        try {
            double sLat = Double.parseDouble(data.get("startLat"));
            double sLng = Double.parseDouble(data.get("startLng"));
            double eLat = Double.parseDouble(data.get("endLat"));
            double eLng = Double.parseDouble(data.get("endLng"));

            Route route = routeRepository.findByRouteCode(routeCode);
            if (route == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Route not found");
            for (double latitude : new double[]{sLat, eLat}) requireRange(latitude, 90);
            for (double longitude : new double[]{sLng, eLng}) requireRange(longitude, 180);

            route.setStartLat(sLat);
            route.setStartLng(sLng);
            route.setEndLat(eLat);
            route.setEndLng(eLng);
            routeRepository.save(route);
            return "Route coordinates updated successfully";
        } catch (NumberFormatException | NullPointerException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coordinates must be numbers");
        }
    }

    private static void requireRange(double value, double limit) {
        if (!(Math.abs(value) <= limit)) { // written this way so NaN is refused too
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coordinates are out of range");
        }
    }
}

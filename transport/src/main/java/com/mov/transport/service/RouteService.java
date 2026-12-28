package com.mov.transport.service;

import com.mov.transport.repository.RouteRepository;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

@Service
public class RouteService {

    private static final String CHARACTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O or 1/I to misread

    private final SecureRandom random = new SecureRandom();
    private final RouteRepository routes;

    public RouteService(RouteRepository routes) {
        this.routes = routes;
    }

    public String generateRouteCode() {
        String code;
        do {
            StringBuilder next = new StringBuilder("BUS-");
            for (int i = 0; i < 4; i++) {
                next.append(CHARACTERS.charAt(random.nextInt(CHARACTERS.length())));
            }
            code = next.toString();
        } while (routes.findByRouteCode(code) != null);
        return code;
    }
}

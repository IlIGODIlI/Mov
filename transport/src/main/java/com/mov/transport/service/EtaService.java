package com.mov.transport.service;

import com.mov.transport.model.BusLocation;
import com.mov.transport.model.Route;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

/** Distance, speed and arrival estimates from GPS updates. */
@Service
public class EtaService {

    static final double DEFAULT_KMH = 25;      // used while the bus is stopped or has just started
    static final double SLOWEST_KMH = 5;
    static final double FASTEST_KMH = 120;     // anything quicker is a GPS jump
    static final double ROAD_FACTOR = 1.3;     // roads are longer than straight lines
    static final Duration STALE_AFTER = Duration.ofMinutes(2);

    public record Eta(Integer minutes, Double distanceKm, boolean stale) {
        static final Eta UNKNOWN = new Eta(null, null, true);
    }

    /** Great-circle distance (haversine). */
    public static double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLng / 2), 2);
        return 2 * 6371 * Math.asin(Math.sqrt(a));
    }

    public void move(BusLocation bus, double latitude, double longitude, Instant now) {
        if (bus.getUpdatedAt() != null) {
            double seconds = Duration.between(bus.getUpdatedAt(), now).toMillis() / 1000.0;
            if (seconds >= 1 && seconds <= STALE_AFTER.toSeconds()) {
                double speed = distanceKm(bus.getLatitude(), bus.getLongitude(), latitude, longitude) / seconds * 3600;
                if (speed <= FASTEST_KMH) {
                    // Smoothing stops one red light from doubling the estimate
                    bus.setSpeedKmh(bus.getSpeedKmh() == null ? speed : 0.7 * bus.getSpeedKmh() + 0.3 * speed);
                }
            }
        }
        bus.setLatitude(latitude);
        bus.setLongitude(longitude);
        bus.setUpdatedAt(now);
    }

    public Eta estimate(BusLocation bus, Route route, Instant now) {
        boolean noDestination = route == null || (route.getEndLat() == 0 && route.getEndLng() == 0);
        if (bus == null || bus.getUpdatedAt() == null || noDestination) {
            return Eta.UNKNOWN;
        }
        double km = ROAD_FACTOR * distanceKm(bus.getLatitude(), bus.getLongitude(), route.getEndLat(), route.getEndLng());
        double rounded = Math.round(km * 10) / 10.0;
        if (Duration.between(bus.getUpdatedAt(), now).compareTo(STALE_AFTER) > 0) {
            return new Eta(null, rounded, true);
        }
        Double speed = bus.getSpeedKmh();
        double kmh = speed == null || speed < SLOWEST_KMH ? DEFAULT_KMH : speed;
        return new Eta((int) Math.ceil(km / kmh * 60), rounded, false);
    }
}

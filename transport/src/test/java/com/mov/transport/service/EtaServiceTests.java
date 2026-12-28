package com.mov.transport.service;

import com.mov.transport.model.BusLocation;
import com.mov.transport.model.Route;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class EtaServiceTests {

    static final Instant NOW = Instant.parse("2027-01-04T08:00:00Z");
    final EtaService service = new EtaService();

    static Route routeEndingAt(double lat, double lng) {
        Route route = new Route();
        route.setEndLat(lat);
        route.setEndLng(lng);
        return route;
    }

    @Test
    void distanceMatchesAKnownValue() {
        // One degree of latitude is about 111.2 km anywhere on Earth
        assertThat(EtaService.distanceKm(28, 77, 29, 77)).isCloseTo(111.2, within(0.1));
        // A degree of longitude is shorter away from the equator
        assertThat(EtaService.distanceKm(60, 0, 60, 1)).isCloseTo(55.6, within(0.1));
    }

    @Test
    void speedComesFromMovement() {
        BusLocation bus = new BusLocation();
        service.move(bus, 28.0, 77.0, NOW);
        assertThat(bus.getSpeedKmh()).isNull();
        service.move(bus, 28.001, 77.0, NOW.plusSeconds(10)); // 111 m in 10 s
        assertThat(bus.getSpeedKmh()).isCloseTo(40, within(0.5));
    }

    @Test
    void gpsJumpsDoNotChangeTheSpeed() {
        BusLocation bus = new BusLocation();
        service.move(bus, 28.0, 77.0, NOW);
        service.move(bus, 28.001, 77.0, NOW.plusSeconds(10));
        double before = bus.getSpeedKmh();
        service.move(bus, 29.0, 77.0, NOW.plusSeconds(20));
        assertThat(bus.getSpeedKmh()).isEqualTo(before);
    }

    @Test
    void estimateUsesDefaultSpeedForAStoppedBus() {
        BusLocation bus = new BusLocation();
        service.move(bus, 28.0, 77.0, NOW);
        EtaService.Eta eta = service.estimate(bus, routeEndingAt(28.1, 77.0), NOW);
        assertThat(eta.distanceKm()).isEqualTo(14.5);
        assertThat(eta.minutes()).isEqualTo(35);
    }

    @Test
    void oldPositionsGiveNoEstimate() {
        BusLocation bus = new BusLocation();
        service.move(bus, 28.0, 77.0, NOW);
        EtaService.Eta eta = service.estimate(bus, routeEndingAt(28.1, 77.0), NOW.plusSeconds(121));
        assertThat(eta.minutes()).isNull();
        assertThat(eta.stale()).isTrue();
    }

    @Test
    void unknownWhenThereIsNoDestination() {
        BusLocation bus = new BusLocation();
        service.move(bus, 28.0, 77.0, NOW);
        assertThat(service.estimate(bus, routeEndingAt(0, 0), NOW).minutes()).isNull();
    }
}

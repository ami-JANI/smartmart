package com.smartmart.auth.web;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.springframework.boot.actuate.health.HealthComponent;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.Status;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.TimeGauge;
import io.micrometer.core.instrument.Timer;

import lombok.RequiredArgsConstructor;

/**
 * The administrators' Monitoring page: the same health checks and metrics
 * Prometheus and Grafana read (SCRUM-59 to SCRUM-62), shown inside SmartMart
 * so they are also visible where Grafana is not running, such as the Render
 * deployment. Counters start from 0 when the application starts.
 */
@Controller
@RequiredArgsConstructor
class MonitoringController {

    private static final long MEGABYTE = 1024 * 1024;

    private final HealthEndpoint health;
    private final MeterRegistry meters;

    @GetMapping("/monitoring")
    String monitoring(Model model) {
        model.addAttribute("servers", List.of(
                server("Primary database", health.healthForPath("primaryDatabase")),
                server("Replica database", health.healthForPath("replicaDatabase"))));
        model.addAttribute("applicationUp", isUp(health.health()));
        model.addAttribute("metrics", metrics());
        model.addAttribute("activeNav", "monitoring");
        return "monitoring";
    }

    private Metrics metrics() {
        return new Metrics(
                formatUptime(uptimeSeconds()),
                megabytes(sumGauges("jvm.memory.used", "heap")),
                megabytes(sumGauges("jvm.memory.max", "heap")),
                (long) meters.find("http.server.requests").timers().stream().mapToLong(Timer::count).sum(),
                (long) meters.find("http.server.requests").tag("outcome", "SERVER_ERROR").timers().stream()
                        .mapToLong(Timer::count).sum(),
                (long) sumCounters("smartmart.sales"),
                sumCounters("smartmart.sales.revenue"),
                (long) zeroIfMissing(gauge("smartmart.stock.alerts.open")));
    }

    private long uptimeSeconds() {
        TimeGauge uptime = meters.find("process.uptime").timeGauge();
        return uptime == null ? 0 : (long) uptime.value(TimeUnit.SECONDS);
    }

    private double gauge(String name) {
        Gauge gauge = meters.find(name).gauge();
        return gauge == null ? Double.NaN : gauge.value();
    }

    private double sumGauges(String name, String area) {
        return meters.find(name).tag("area", area).gauges().stream()
                .mapToDouble(Gauge::value).filter(value -> value >= 0).sum();
    }

    private double sumCounters(String name) {
        return meters.find(name).counters().stream().mapToDouble(Counter::count).sum();
    }

    private static double zeroIfMissing(double value) {
        return Double.isNaN(value) ? 0 : value;
    }

    private static long megabytes(double bytes) {
        return Math.round(bytes / MEGABYTE);
    }

    static String formatUptime(long seconds) {
        Duration d = Duration.ofSeconds(seconds);
        if (d.toDays() > 0) {
            return d.toDays() + " d " + d.toHoursPart() + " h";
        }
        if (d.toHours() > 0) {
            return d.toHours() + " h " + d.toMinutesPart() + " min";
        }
        return d.toMinutes() + " min " + d.toSecondsPart() + " s";
    }

    private static boolean isUp(HealthComponent component) {
        return component != null && Status.UP.equals(component.getStatus());
    }

    private static Server server(String name, HealthComponent component) {
        Map<String, Object> details = component instanceof Health h ? h.getDetails() : Map.of();
        return new Server(name, isUp(component), Boolean.TRUE.equals(details.get("inRecovery")),
                details.get("lagSeconds") == null ? null : details.get("lagSeconds").toString());
    }

    /** One database server: whether it answers, whether it is a streaming replica, and its lag. */
    record Server(String name, boolean up, boolean replica, String lagSeconds) {
    }

    /** The figures on the page. Counters are since the application started. */
    record Metrics(String uptime, long heapUsedMb, long heapMaxMb, long requests, long serverErrors,
                   long sales, double revenue, long openAlerts) {
    }
}

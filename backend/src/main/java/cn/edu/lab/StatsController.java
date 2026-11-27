package cn.edu.lab;

import jakarta.servlet.http.HttpServletRequest;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/stats")
public class StatsController {

    private final BookingMapper bookings;
    private final CatalogMapper catalog;
    private final SchedulingService schedules;
    private final Clock clock;

    public StatsController(
        BookingMapper bookings,
        CatalogMapper catalog,
        SchedulingService schedules,
        Clock clock
    ) {
        this.bookings = bookings;
        this.catalog = catalog;
        this.schedules = schedules;
        this.clock = clock;
    }

    @GetMapping
    public Map<String, Object> stats(
        @RequestParam LocalDate start,
        @RequestParam LocalDate end,
        HttpServletRequest request
    ) {
        Access.admin(request);
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        if (days < 1 || days > 31) throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "统计范围为 1 至 31 天"
        );
        var current = bookings.between(start, end);
        var prior = bookings.between(start.minusDays(days), start.minusDays(1));
        var openSlots = scheduledSlots(start, end);
        var priorSlots = scheduledSlots(start.minusDays(days), start.minusDays(1));

        var trend = new ArrayList<Map<String, Object>>();
        for (var date = start; !date.isAfter(end); date = date.plusDays(1)) {
            String day = date.toString();
            long count = current
                .stream()
                .filter(row -> day.equals(row.get("date")))
                .count();
            trend.add(Map.of("date", day, "count", count));
        }

        var usedByCategory = new HashMap<String, Long>();
        long used = 0;
        var now = LocalDateTime.now(clock);
        for (var row : current) {
            if (used(row, now)) {
                used++;
                usedByCategory.merge((String) row.get("category"), 1L, Long::sum);
            }
        }
        var categories = new ArrayList<Map<String, Object>>();
        for (var item : openSlots.entrySet()) {
            categories.add(
                Map.of(
                    "name",
                    item.getKey(),
                    "percent",
                    percent(usedByCategory.getOrDefault(item.getKey(), 0L), item.getValue())
                )
            );
        }
        long totalSlots = openSlots.values().stream().mapToLong(Long::longValue).sum();
        long priorUsed = prior
            .stream()
            .filter(row -> used(row, now))
            .count();
        long priorTotalSlots = priorSlots.values().stream().mapToLong(Long::longValue).sum();
        long approved = countStatus(current, "已通过") + countStatus(current, "已完成");
        long priorApproved = countStatus(prior, "已通过") + countStatus(prior, "已完成");

        return Map.of(
            "total",
            current.size(),
            "approved",
            approved,
            "pending",
            bookings.pendingCount(),
            "usage",
            percent(used, totalSlots),
            "trend",
            trend,
            "categories",
            categories,
            "totalChange",
            change(current.size(), prior.size()),
            "approvedChange",
            change(approved, priorApproved),
            "usageChange",
            percent(used, totalSlots) - percent(priorUsed, priorTotalSlots)
        );
    }

    private Map<String, Long> scheduledSlots(LocalDate start, LocalDate end) {
        var result = new LinkedHashMap<String, Long>();
        for (String category : List.of("计算机", "化学", "生物", "物理", "工程")) result.put(category, 0L);
        for (var lab : catalog.labs()) {
            if (!"开放中".equals(lab.get("status"))) continue;
            long id = ((Number) lab.get("id")).longValue();
            var schedule = schedules.read(id, (String) lab.get("hours"));
            for (var date = start; !date.isAfter(end); date = date.plusDays(1)) {
                if (date.isAfter(LocalDate.now(clock).plusDays(90))) continue;
                result.merge(
                    (String) lab.get("category"),
                    (long) schedules.slotsOn(schedule, date).size(),
                    Long::sum
                );
            }
        }
        return result;
    }

    private long countStatus(List<Map<String, Object>> rows, String status) {
        return rows
            .stream()
            .filter(row -> status.equals(row.get("status")))
            .count();
    }

    private boolean used(Map<String, Object> row, LocalDateTime now) {
        if ("已完成".equals(row.get("status"))) return true;
        if (!"已通过".equals(row.get("status"))) return false;
        var date = LocalDate.parse((String) row.get("date"));
        var end = LocalTime.parse(((String) row.get("slot")).substring(6));
        return !date.atTime(end).isAfter(now);
    }

    private long percent(long count, long total) {
        return total == 0 ? 0 : Math.min(100, Math.round((count * 100.0) / total));
    }

    private String change(long current, long prior) {
        if (prior == 0) return "—";
        long change = Math.round(((current - prior) * 100.0) / prior);
        return (change > 0 ? "+" : "") + change + "%";
    }
}

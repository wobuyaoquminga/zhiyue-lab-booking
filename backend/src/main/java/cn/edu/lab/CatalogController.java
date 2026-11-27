package cn.edu.lab;

import jakarta.servlet.http.HttpServletRequest;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class CatalogController {

    private final CatalogMapper catalog;
    private final BookingMapper bookings;
    private final SchedulingService schedules;
    private final Clock clock;

    public CatalogController(
        CatalogMapper catalog,
        BookingMapper bookings,
        SchedulingService schedules,
        Clock clock
    ) {
        this.catalog = catalog;
        this.bookings = bookings;
        this.schedules = schedules;
        this.clock = clock;
    }

    @GetMapping("/labs")
    public List<Map<String, Object>> labs(
        @RequestParam(required = false) LocalDate date,
        @RequestParam(required = false) String time,
        HttpServletRequest request
    ) {
        Access.user(request);
        return labsOn(date == null ? LocalDate.now(clock) : date, time);
    }

    /** 列出实验室及当天空闲时段，供页面接口和 AI 助手共用。 */
    public List<Map<String, Object>> labsOn(LocalDate day, String time) {
        var occupied = bookings.occupied(day, day);
        var now = LocalDateTime.now(clock);
        var labs = catalog.labs();
        for (var lab : labs) {
            var free = availableSlots(
                lab,
                day,
                occupied,
                now,
                schedules.read(((Number) lab.get("id")).longValue(), (String) lab.get("hours"))
            );
            lab.put("freeSlots", free.size());
            lab.put("availableSlots", free);
            lab.put("matchesTime", time == null || free.contains(time));
        }
        return labs;
    }

    @GetMapping("/labs/{id}")
    public Map<String, Object> detail(@PathVariable long id, HttpServletRequest request) {
        Access.user(request);
        return labDetail(id);
    }

    public Map<String, Object> labDetail(long id) {
        var lab = catalog.lab(id);
        if (lab == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "实验室不存在");
        lab.put("equipment", catalog.labEquipment(id));
        lab.put("schedule", schedules.read(id, (String) lab.get("hours")));
        return lab;
    }

    @GetMapping("/labs/{id}/photo")
    public ResponseEntity<byte[]> photo(@PathVariable long id, HttpServletRequest request) {
        Access.user(request);
        String image = catalog.labPhoto(id);
        if (image == null) return ResponseEntity.notFound().build();

        int separator = image.indexOf(";base64,");
        if (!image.startsWith("data:image/") || separator < 0) return ResponseEntity.notFound().build();
        try {
            var type = MediaType.parseMediaType(image.substring(5, separator));
            var bytes = Base64.getDecoder().decode(image.substring(separator + 8));
            return ResponseEntity.ok().contentType(type).body(bytes);
        } catch (IllegalArgumentException error) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/labs/{id}/availability")
    public Map<LocalDate, List<String>> availability(
        @PathVariable long id,
        @RequestParam LocalDate start,
        @RequestParam(defaultValue = "7") int days,
        HttpServletRequest request
    ) {
        Access.user(request);
        return availabilityOf(id, start, days);
    }

    public Map<LocalDate, List<String>> availabilityOf(long id, LocalDate start, int days) {
        var lab = catalog.lab(id);
        if (lab == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "实验室不存在");
        if (days < 1 || days > 14) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "日期范围无效");
        var occupied = bookings.occupied(start, start.plusDays(days - 1));
        var schedule = schedules.read(id, (String) lab.get("hours"));
        var result = new LinkedHashMap<LocalDate, List<String>>();
        for (int offset = 0; offset < days; offset++) {
            var date = start.plusDays(offset);
            result.put(date, availableSlots(lab, date, occupied, LocalDateTime.now(clock), schedule));
        }
        return result;
    }

    private List<String> availableSlots(
        Map<String, Object> lab,
        LocalDate date,
        List<BookingMapper.OccupiedSlot> occupied,
        LocalDateTime now,
        SchedulingService.Config schedule
    ) {
        if (
            !"开放中".equals(lab.get("status")) || date.isAfter(now.toLocalDate().plusDays(90))
        ) return List.of();
        long id = ((Number) lab.get("id")).longValue();
        return schedules
            .slotsOn(schedule, date)
            .stream()
            .filter(slot -> BookingService.slotStart(date, slot).isAfter(now))
            .filter(slot ->
                occupied
                    .stream()
                    .noneMatch(row -> row.labId() == id && row.date().equals(date) && row.slot().equals(slot))
            )
            .toList();
    }
}

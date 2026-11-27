package cn.edu.lab;

import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SchedulingService {

    public record Day(int dayOfWeek, String opensAt, String closesAt, List<String> slots) {}

    public record Config(boolean configured, List<Day> weekly, List<LocalDate> closedDates) {}

    public record Input(List<Day> weekly, List<LocalDate> closedDates) {}

    private final SchedulingMapper schedules;
    private final CatalogMapper catalog;
    private final Clock clock;

    public SchedulingService(SchedulingMapper schedules, CatalogMapper catalog, Clock clock) {
        this.schedules = schedules;
        this.catalog = catalog;
        this.clock = clock;
    }

    public Config read(long labId, String legacyHours) {
        var rows = schedules.days(labId);
        if (rows.isEmpty()) {
            String[] hours = legacyHours.split("–");
            var weekly = new ArrayList<Day>();
            for (int day = 1; day <= 7; day++) {
                weekly.add(new Day(day, hours[0], hours[1], legacySlots(legacyHours)));
            }
            return new Config(false, weekly, List.of());
        }
        var allSlots = schedules.slots(labId);
        var weekly = new ArrayList<Day>();
        for (var row : rows) {
            int day = ((Number) row.get("dayOfWeek")).intValue();
            var slots = allSlots
                .stream()
                .filter(item -> ((Number) item.get("dayOfWeek")).intValue() == day)
                .map(item -> (String) item.get("slot"))
                .toList();
            weekly.add(new Day(day, (String) row.get("opensAt"), (String) row.get("closesAt"), slots));
        }
        var closed = schedules.closures(labId).stream().map(LocalDate::parse).toList();
        return new Config(true, weekly, closed);
    }

    public List<String> slotsFor(long labId, LocalDate date, String legacyHours) {
        return slotsOn(read(labId, legacyHours), date);
    }

    public List<String> slotsOn(Config config, LocalDate date) {
        if (config.closedDates().contains(date)) return List.of();
        return config
            .weekly()
            .stream()
            .filter(day -> day.dayOfWeek() == date.getDayOfWeek().getValue())
            .findFirst()
            .map(Day::slots)
            .orElse(List.of());
    }

    @Transactional
    public void save(long labId, Input input) {
        var lab = catalog.lockLab(labId);
        if (lab == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "实验室不存在");
        var config = validate(input);
        var now = LocalDateTime.now(clock);
        for (var booking : schedules.activeBookings(labId, now.toLocalDate())) {
            var date = LocalDate.parse((String) booking.get("date"));
            var slot = (String) booking.get("slot");
            if (
                date.atTime(LocalTime.parse(slot.substring(0, 5))).isAfter(now) &&
                !slotsOn(config, date).contains(slot)
            ) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "现有有效预约使用了被移除或关闭的时段"
                );
            }
        }
        schedules.deleteSlots(labId);
        schedules.deleteDays(labId);
        schedules.deleteFutureClosures(labId, now.toLocalDate());
        for (var day : config.weekly()) {
            schedules.insertDay(labId, day.dayOfWeek(), day.opensAt(), day.closesAt());
            for (var slot : day.slots()) schedules.insertSlot(labId, day.dayOfWeek(), slot);
        }
        for (var date : config.closedDates()) schedules.insertClosure(labId, date);
    }

    private Config validate(Input input) {
        if (
            input == null ||
            input.weekly() == null ||
            input.weekly().size() != 7 ||
            input.closedDates() == null
        ) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请配置完整的七天开放时间");
        }
        var days = new HashSet<Integer>();
        for (var day : input.weekly()) {
            if (
                day == null ||
                day.dayOfWeek() < 1 ||
                day.dayOfWeek() > 7 ||
                !days.add(day.dayOfWeek()) ||
                day.slots() == null
            ) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "星期设置无效");
            }
            if (day.opensAt() == null && day.closesAt() == null && day.slots().isEmpty()) continue;
            var open = time(day.opensAt());
            var close = time(day.closesAt());
            if (!open.isBefore(close) || day.slots().isEmpty() || day.slots().size() > 24) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "开放时间或时段无效");
            }
            LocalTime previousEnd = null;
            for (var slot : day.slots()) {
                if (slot == null || !slot.matches("[0-2][0-9]:[0-5][0-9]–[0-2][0-9]:[0-5][0-9]")) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "时段须为 HH:mm–HH:mm");
                }
                var start = time(slot.substring(0, 5));
                var end = time(slot.substring(6));
                if (
                    start.isBefore(open) ||
                    end.isAfter(close) ||
                    !start.isBefore(end) ||
                    (previousEnd != null && start.isBefore(previousEnd))
                ) {
                    throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "时段必须按开始时间排序、互不重叠且位于开放时间内"
                    );
                }
                previousEnd = end;
            }
        }
        var today = LocalDate.now(clock);
        var closures = new HashSet<LocalDate>();
        for (var date : input.closedDates()) {
            if (
                date == null ||
                date.isBefore(today) ||
                date.isAfter(today.plusDays(90)) ||
                !closures.add(date)
            ) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "关闭日期须在未来 90 天内且不重复");
            }
        }
        return new Config(true, input.weekly(), input.closedDates());
    }

    private LocalTime time(String value) {
        if (value == null || !value.matches("[0-2][0-9]:[0-5][0-9]")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "时间须为 HH:mm");
        }
        try {
            return LocalTime.parse(value);
        } catch (RuntimeException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "时间无效");
        }
    }

    private List<String> legacySlots(String hours) {
        var result = new ArrayList<>(List.of("08:00–10:00", "10:00–12:00", "14:00–16:00", "16:00–18:00"));
        if (hours.endsWith("22:00")) result.add("20:00–22:00");
        return result;
    }
}

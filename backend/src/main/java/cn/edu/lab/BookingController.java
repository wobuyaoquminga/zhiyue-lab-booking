package cn.edu.lab;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingMapper bookings;
    private final BookingService service;
    private final Clock clock;

    public BookingController(BookingMapper bookings, BookingService service, Clock clock) {
        this.bookings = bookings;
        this.service = service;
        this.clock = clock;
    }

    @GetMapping
    public List<Map<String, Object>> list(HttpServletRequest request) {
        return bookings.personal(Access.user(request).id(), LocalDate.now(clock));
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable long id, HttpServletRequest request) {
        return service.personalDetail(id, Access.user(request).id());
    }

    @PostMapping
    public Map<String, String> create(@Valid @RequestBody BookingForm form, HttpServletRequest request) {
        service.create(form, Access.user(request).id());
        return Map.of("message", "预约已提交");
    }

    @PostMapping("/{id}/cancel")
    public Map<String, Object> cancel(@PathVariable long id, HttpServletRequest request) {
        long userId = Access.user(request).id();
        service.cancel(id, userId);
        return service.personalDetail(id, userId);
    }

    @PostMapping("/{id}/edit")
    public Map<String, String> edit(
        @PathVariable long id,
        @Valid @RequestBody BookingForm form,
        HttpServletRequest request
    ) {
        service.edit(id, form, Access.user(request).id());
        return Map.of("message", "预约已修改");
    }

    @PostMapping("/{id}/archive")
    public void archive(@PathVariable long id, HttpServletRequest request) {
        service.archive(id, Access.user(request).id());
    }
}

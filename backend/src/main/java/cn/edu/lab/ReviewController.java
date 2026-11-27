package cn.edu.lab;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin")
public class ReviewController {

    public record ReviewForm(boolean approved, @Size(max = 500) String reason) {}

    public record ReopenForm(@NotBlank @Size(max = 500) String reason) {}

    private final BookingMapper bookings;
    private final BookingService service;
    private final Clock clock;

    public ReviewController(BookingMapper bookings, BookingService service, Clock clock) {
        this.bookings = bookings;
        this.service = service;
        this.clock = clock;
    }

    @GetMapping("/reviews")
    public List<Map<String, Object>> reviews(HttpServletRequest request) {
        Access.admin(request);
        return bookings.all();
    }

    @GetMapping("/reviews/{id}/history")
    public List<Map<String, Object>> history(@PathVariable long id, HttpServletRequest request) {
        Access.admin(request);
        return bookings.reviewHistory(id);
    }

    @Transactional
    @PostMapping("/reviews/{id}")
    public void review(
        @PathVariable long id,
        @Valid @RequestBody ReviewForm form,
        HttpServletRequest request
    ) {
        long reviewerId = Access.admin(request).id();
        if (!form.approved() && (form.reason() == null || form.reason().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请输入驳回原因");
        }
        String status = form.approved() ? "已通过" : "已驳回";
        String reason = form.approved() ? null : form.reason().trim();
        var now = LocalDateTime.now(clock);
        if (bookings.review(id, status, reason, now) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "预约已处理或不存在");
        }
        bookings.logReview(id, reviewerId, "待审核", status, reason, now);
    }

    @PostMapping("/reviews/{id}/reopen")
    public void reopen(
        @PathVariable long id,
        @Valid @RequestBody ReopenForm form,
        HttpServletRequest request
    ) {
        service.reopen(id, Access.admin(request).id(), form.reason().trim());
    }
}

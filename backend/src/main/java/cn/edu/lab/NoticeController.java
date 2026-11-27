package cn.edu.lab;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class NoticeController {

    public record NoticeForm(
        @NotBlank @Size(max = 120) String title,
        @NotBlank @Size(max = 10000) String body,
        boolean published
    ) {}

    private final CatalogMapper catalog;
    private final Clock clock;

    public NoticeController(CatalogMapper catalog, Clock clock) {
        this.catalog = catalog;
        this.clock = clock;
    }

    @GetMapping("/notices")
    public List<Map<String, Object>> publishedNotices(HttpServletRequest request) {
        Access.user(request);
        return catalog.publishedNotices();
    }

    @GetMapping("/admin/notices")
    public List<Map<String, Object>> notices(HttpServletRequest request) {
        Access.admin(request);
        return catalog.notices();
    }

    @PostMapping({ "/admin/notices", "/admin/notices/{id}" })
    public void saveNotice(
        @PathVariable(required = false) Long id,
        @Valid @RequestBody NoticeForm form,
        HttpServletRequest request
    ) {
        long userId = Access.admin(request).id();
        var publishedAt = form.published() ? LocalDateTime.now(clock) : null;
        if (id == null) {
            catalog.addNotice(form, publishedAt, userId);
        } else if (catalog.updateNotice(id, form, publishedAt, userId) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "公告不存在");
        }
    }

    @PostMapping("/admin/notices/{id}/status")
    public void noticeStatus(
        @PathVariable long id,
        @RequestBody Map<String, Boolean> form,
        HttpServletRequest request
    ) {
        long userId = Access.admin(request).id();
        var publishedAt = Boolean.TRUE.equals(form.get("published")) ? LocalDateTime.now(clock) : null;
        if (catalog.changeNoticeStatus(id, publishedAt, userId) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "公告不存在");
        }
    }

    @PostMapping(path = "/admin/notices/{id}/delete", consumes = MediaType.APPLICATION_JSON_VALUE)
    public void delete(@PathVariable long id, HttpServletRequest request) {
        Access.admin(request);
        if (catalog.deleteNotice(id) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "公告不存在");
        }
    }
}

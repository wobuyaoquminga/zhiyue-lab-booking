package cn.edu.lab;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin")
public class LabAdminController {

    public record LabForm(
        @NotBlank @Size(max = 24) String code,
        @NotBlank @Size(max = 80) String name,
        @Pattern(regexp = "计算机|生物|化学|物理|工程") @NotBlank String category,
        @NotBlank @Size(max = 80) String location,
        @Positive int capacity,
        @NotBlank @Pattern(regexp = "开放中|维护中|暂停预约") String status,
        @Size(max = 2800000) String photo,
        @NotNull @Size(max = 600) String notes
    ) {}

    private final CatalogMapper catalog;
    private final BookingMapper bookings;
    private final Clock clock;

    public LabAdminController(CatalogMapper catalog, BookingMapper bookings, Clock clock) {
        this.catalog = catalog;
        this.bookings = bookings;
        this.clock = clock;
    }

    @GetMapping("/labs")
    public List<Map<String, Object>> labs(HttpServletRequest request) {
        Access.admin(request);
        return catalog.labs();
    }

    @Transactional
    @PostMapping({ "/labs", "/labs/{id}" })
    public void saveLab(
        @PathVariable(required = false) Long id,
        @Valid @RequestBody LabForm form,
        HttpServletRequest request
    ) {
        Access.admin(request);
        if (
            form.photo() != null && !form.photo().matches("data:image/(png|jpeg|webp);base64,[A-Za-z0-9+/=]+")
        ) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请上传 PNG、JPG 或 WebP 图片");
        }
        try {
            if (id == null) {
                catalog.addLab(form);
            } else {
                if (catalog.lockLab(id) == null) throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "实验室不存在"
                );
                catalog.updateLab(id, form);
            }
        } catch (DuplicateKeyException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "房间编号已存在");
        }
    }

    @Transactional
    @PostMapping("/labs/{id}/delete")
    public void deleteLab(@PathVariable long id, HttpServletRequest request) {
        Access.admin(request);
        if (catalog.lockLab(id) == null) throw new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "实验室不存在"
        );
        if (bookings.upcoming(id, LocalDate.now(clock)) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "仍有待审核或已通过的近期预约");
        }
        if (catalog.activeProjects(id) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "请先调整或归档关联的实验项目");
        }
        catalog.deleteLab(id);
    }
}

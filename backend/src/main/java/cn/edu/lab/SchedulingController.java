package cn.edu.lab;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/labs/{id}/schedule")
public class SchedulingController {

    private final SchedulingService schedules;
    private final CatalogMapper catalog;

    public SchedulingController(SchedulingService schedules, CatalogMapper catalog) {
        this.schedules = schedules;
        this.catalog = catalog;
    }

    @GetMapping
    public SchedulingService.Config get(@PathVariable long id, HttpServletRequest request) {
        Access.admin(request);
        var lab = catalog.lab(id);
        if (lab == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "实验室不存在");
        return schedules.read(id, (String) lab.get("hours"));
    }

    @PutMapping
    public void save(
        @PathVariable long id,
        @RequestBody SchedulingService.Input input,
        HttpServletRequest request
    ) {
        Access.admin(request);
        schedules.save(id, input);
    }
}

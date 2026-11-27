package cn.edu.lab;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/admin/consumables")
public class ConsumableController {

    public record ItemForm(
        @NotBlank @Size(max = 30) String code,
        @NotBlank @Size(max = 80) String name,
        @NotBlank @Size(max = 40) String category,
        @NotBlank @Size(max = 20) String unit
    ) {}

    public record MovementForm(
        @NotBlank @Pattern(regexp = "[0-9a-fA-F-]{36}") String requestId,
        @Positive long consumableId,
        @NotBlank @Pattern(regexp = "IN|OUT") String direction,
        @NotNull JsonNode quantity,
        @NotBlank @Size(max = 200) String purpose
    ) {}

    private final ConsumableMapper consumables;

    public ConsumableController(ConsumableMapper consumables) {
        this.consumables = consumables;
    }

    @GetMapping
    public List<Map<String, Object>> items(HttpServletRequest request) {
        Access.admin(request);
        return consumables.items();
    }

    @Transactional
    @PostMapping({ "", "/{id}" })
    public void save(
        @PathVariable(required = false) Long id,
        @Valid @RequestBody ItemForm form,
        HttpServletRequest request
    ) {
        Access.admin(request);
        try {
            if (id == null) consumables.add(form);
            else if (consumables.update(id, form) == 0) throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "耗材不存在或已归档"
            );
        } catch (DuplicateKeyException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "耗材编号已存在");
        }
    }

    @Transactional
    @PostMapping("/{id}/archive")
    public void archive(@PathVariable long id, HttpServletRequest request) {
        long actorId = Access.admin(request).id();
        var item = consumables.lockItem(id);
        if (item == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "耗材不存在或已归档");
        int stock = ((Number) item.get("stock")).intValue();
        consumables.archive(id);
        consumables.addMovement(UUID.randomUUID().toString(), id, "ARCHIVE", 0, stock, "归档耗材", actorId);
    }

    @Transactional
    @PostMapping(path = "/{id}/delete", consumes = MediaType.APPLICATION_JSON_VALUE)
    public void delete(@PathVariable long id, HttpServletRequest request) {
        Access.admin(request);
        if (consumables.lockForDelete(id) == null) throw new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "耗材不存在"
        );
        consumables.deleteHistory(id);
        consumables.deleteItem(id);
    }

    @GetMapping("/history")
    public Map<String, Object> history(
        @RequestParam(defaultValue = "1") int page,
        HttpServletRequest request
    ) {
        Access.admin(request);
        if (page < 1 || page > 1000000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "页码无效");
        int size = 20;
        return Map.of(
            "items",
            consumables.history(size, (long) (page - 1) * size),
            "total",
            consumables.historyCount(),
            "page",
            page,
            "size",
            size
        );
    }

    @Transactional
    @PostMapping("/movements")
    public void move(@Valid @RequestBody MovementForm form, HttpServletRequest request) {
        var actor = Access.admin(request);
        JsonNode value = form.quantity();
        if (
            !value.isIntegralNumber() || !value.canConvertToInt() || value.intValue() <= 0
        ) throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "出入库数量必须是正整数，且不超过整数上限"
        );
        int quantity = value.intValue();
        var item = consumables.lockItem(form.consumableId());
        if (item == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "耗材不存在或已归档");
        long current = ((Number) item.get("stock")).longValue();
        long after = "IN".equals(form.direction()) ? current + quantity : current - quantity;
        if (after < 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "库存不足");
        if (after > Integer.MAX_VALUE) throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "库存超出上限"
        );
        try {
            consumables.addMovement(
                form.requestId(),
                form.consumableId(),
                form.direction(),
                quantity,
                (int) after,
                form.purpose().trim(),
                actor.id()
            );
        } catch (DuplicateKeyException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该出入库请求已处理，请刷新流水");
        }
        consumables.setStock(form.consumableId(), (int) after);
    }
}

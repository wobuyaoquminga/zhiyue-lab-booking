package cn.edu.lab;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class RepairController {
    public record CreateForm(
        Long labId,
        Long equipmentId,
        @NotBlank @Pattern(regexp = "设备故障|设施故障|环境问题|其他") String faultCategory,
        @NotBlank @Size(max = 100) String title,
        @NotBlank @Size(max = 1000) String description,
        @NotBlank @Size(max = 36) String clientKey
    ) {}

    public record EditForm(
        Long labId,
        Long equipmentId,
        @NotBlank @Pattern(regexp = "设备故障|设施故障|环境问题|其他") String faultCategory,
        @NotBlank @Size(max = 100) String title,
        @NotBlank @Size(max = 1000) String description
    ) {}

    public record ProcessForm(
        @NotBlank @Pattern(regexp = "待处理|处理中|已完成|已驳回") String status,
        @NotBlank @Size(max = 1000) String note,
        @Size(max = 1000) String result
    ) {}

    private final RepairMapper repairs;

    public RepairController(RepairMapper repairs) {
        this.repairs = repairs;
    }

    @GetMapping("/repairs/options")
    public Map<String, Object> options(HttpServletRequest request) {
        Access.user(request);
        return Map.of("labs", repairs.availableLabs(), "equipment", repairs.availableEquipment());
    }

    @GetMapping("/repairs")
    public List<Map<String, Object>> personal(HttpServletRequest request) {
        return repairs.personal(Access.user(request).id());
    }

    @GetMapping("/repairs/{id}")
    public Map<String, Object> detail(@PathVariable long id, HttpServletRequest request) {
        var row = repairs.personalDetail(id, Access.user(request).id());
        if (row == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "报修记录不存在");
        row.put("events", repairs.events(id));
        return row;
    }

    @Transactional
    @PostMapping("/repairs")
    public Map<String, Object> create(@Valid @RequestBody CreateForm form, HttpServletRequest request) {
        long userId = Access.user(request).id();
        String title = form.title().trim();
        String description = form.description().trim();
        if (title.isEmpty() || description.isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写报修标题和故障描述");
        Long existing = repairs.byClientKey(userId, form.clientKey());
        if (existing != null) return detail(existing, request);
        Long labId = validatedLabId(form.labId(), form.equipmentId());
        Long equipmentId = form.equipmentId();
        var row = new HashMap<String, Object>();
        row.put("reporterId", userId);
        row.put("labId", labId);
        row.put("equipmentId", equipmentId);
        row.put("faultCategory", form.faultCategory());
        row.put("title", title);
        row.put("description", description);
        row.put("clientKey", form.clientKey());
        try {
            repairs.create(row);
        } catch (DuplicateKeyException error) {
            Long id = repairs.byClientKey(userId, form.clientKey());
            if (id != null) return detail(id, request);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该设备已有未完成的报修，请先查看原记录");
        }
        long id = ((Number) row.get("id")).longValue();
        repairs.addEvent(id, userId, null, "待处理", "提交报修");
        return detail(id, request);
    }

    @Transactional
    @PostMapping("/repairs/{id}/edit")
    public Map<String, Object> edit(@PathVariable long id, @Valid @RequestBody EditForm form,
                                    HttpServletRequest request) {
        long userId = Access.user(request).id();
        var current = repairs.lockTicket(id);
        if (current == null || ((Number) current.get("reporterId")).longValue() != userId)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "报修记录不存在");
        if (!"待处理".equals(current.get("status")))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "只有待处理工单可修改");
        String title = form.title().trim();
        String description = form.description().trim();
        if (title.isEmpty() || description.isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写报修标题和故障描述");
        Long labId = validatedLabId(form.labId(), form.equipmentId());
        var row = new HashMap<String, Object>();
        row.put("id", id);
        row.put("labId", labId);
        row.put("equipmentId", form.equipmentId());
        row.put("faultCategory", form.faultCategory());
        row.put("title", title);
        row.put("description", description);
        try {
            repairs.edit(row);
        } catch (DuplicateKeyException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该设备已有未完成的报修");
        }
        repairs.addEvent(id, userId, "待处理", "待处理", "修改报修内容");
        return detail(id, request);
    }

    @Transactional
    @PostMapping("/repairs/{id}/withdraw")
    public Map<String, Object> withdraw(@PathVariable long id, HttpServletRequest request) {
        long userId = Access.user(request).id();
        var current = repairs.lockTicket(id);
        if (current == null || ((Number) current.get("reporterId")).longValue() != userId)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "报修记录不存在");
        if (!"待处理".equals(current.get("status")))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "只有待处理工单可撤回");
        repairs.withdraw(id);
        repairs.addEvent(id, userId, "待处理", "已撤回", "撤回报修");
        return detail(id, request);
    }

    private Long validatedLabId(Long labId, Long equipmentId) {
        if (labId != null && labId <= 0 || equipmentId != null && equipmentId <= 0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "关联编号无效");
        if (equipmentId != null) {
            var device = repairs.lockEquipment(equipmentId);
            if (device == null || Boolean.TRUE.equals(device.get("deleted")) || "停用".equals(device.get("status")))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "所选设备已停用或删除");
            long deviceLabId = ((Number) device.get("labId")).longValue();
            if (labId != null && labId != deviceLabId)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "设备与实验室不匹配");
            labId = deviceLabId;
        }
        if (labId != null) {
            var lab = repairs.lockLab(labId);
            if (lab == null || Boolean.TRUE.equals(lab.get("deleted")))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "所选实验室已删除");
        }
        return labId;
    }

    @GetMapping("/admin/repairs")
    public List<Map<String, Object>> all(HttpServletRequest request) {
        Access.admin(request);
        return repairs.all();
    }

    @GetMapping("/admin/repairs/{id}")
    public Map<String, Object> adminDetail(@PathVariable long id, HttpServletRequest request) {
        Access.admin(request);
        var row = repairs.adminDetail(id);
        if (row == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "报修记录不存在");
        row.put("events", repairs.events(id));
        return row;
    }

    @Transactional
    @PostMapping("/admin/repairs/{id}")
    public Map<String, Object> process(@PathVariable long id, @Valid @RequestBody ProcessForm form,
                                       HttpServletRequest request) {
        long actorId = Access.admin(request).id();
        var current = repairs.lockTicket(id);
        if (current == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "报修记录不存在");
        String before = (String) current.get("status");
        String after = form.status();
        if ("已完成".equals(before) || "已驳回".equals(before) || "已撤回".equals(before) ||
            "处理中".equals(before) && "待处理".equals(after) ||
            "待处理".equals(before) && "待处理".equals(after))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "当前状态不能这样处理");
        String note = form.note().trim();
        if (note.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写处理记录");
        boolean terminal = "已完成".equals(after) || "已驳回".equals(after);
        String result = form.result() == null ? "" : form.result().trim();
        if (terminal && result.isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "完成或驳回时必须填写处理结果");
        repairs.update(id, after, terminal ? result : null);
        repairs.addEvent(id, actorId, before, after, note);
        return adminDetail(id, request);
    }
}

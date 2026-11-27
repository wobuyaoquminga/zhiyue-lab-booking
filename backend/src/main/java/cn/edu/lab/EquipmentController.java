package cn.edu.lab;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin")
public class EquipmentController {

    public record EquipmentForm(
        @NotBlank @Size(max = 30) String code,
        @NotBlank @Size(max = 80) String name,
        @Positive long labId,
        @Positive Long categoryId,
        @Positive int quantity,
        @NotBlank @Pattern(regexp = "正常|维护中|停用") String status,
        @NotNull @Size(max = 600) String notes
    ) {}

    public record CategoryForm(@NotBlank @Size(max = 40) String name) {}

    private final EquipmentMapper equipment;
    private final CatalogMapper catalog;

    public EquipmentController(EquipmentMapper equipment, CatalogMapper catalog) {
        this.equipment = equipment;
        this.catalog = catalog;
    }

    @GetMapping("/equipment")
    public List<Map<String, Object>> equipment(HttpServletRequest request) {
        Access.admin(request);
        return equipment.list();
    }

    @GetMapping("/equipment-categories")
    public List<Map<String, Object>> categories(HttpServletRequest request) {
        Access.admin(request);
        return equipment.categories();
    }

    @Transactional
    @PostMapping({ "/equipment-categories", "/equipment-categories/{id}" })
    public void saveCategory(
        @PathVariable(required = false) Long id,
        @Valid @RequestBody CategoryForm form,
        HttpServletRequest request
    ) {
        Access.admin(request);
        String name = form.name().trim();
        if (name.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "分类名称不能为空");
        try {
            if (id == null) {
                if (equipment.restoreCategory(name) == 0) equipment.addCategory(name);
            } else if (equipment.updateCategory(id, name) == 0) throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "分类不存在"
            );
        } catch (DuplicateKeyException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "分类名称已存在");
        }
    }

    @Transactional
    @PostMapping("/equipment-categories/{id}/delete")
    public void deleteCategory(@PathVariable long id, HttpServletRequest request) {
        Access.admin(request);
        if (equipment.lockCategory(id) == null) throw new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "分类不存在"
        );
        if (equipment.categoryUsage(id) > 0) throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "该分类仍有在用设备，请先调整设备分类"
        );
        equipment.deleteCategory(id);
    }

    @Transactional
    @PostMapping({ "/equipment", "/equipment/{id}" })
    public void saveEquipment(
        @PathVariable(required = false) Long id,
        @Valid @RequestBody EquipmentForm form,
        HttpServletRequest request
    ) {
        Access.admin(request);
        if (catalog.lockLab(form.labId()) == null) throw new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "实验室不存在"
        );
        if (id == null && form.categoryId() == null) throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "请选择设备分类"
        );
        if (
            form.categoryId() != null && equipment.lockCategory(form.categoryId()) == null
        ) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "设备分类不存在");
        try {
            if (id == null) {
                equipment.add(form);
            } else if (equipment.update(id, form) == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "设备不存在");
            }
        } catch (DuplicateKeyException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "资产编号已存在");
        }
    }

    @PostMapping("/equipment/{id}/delete")
    public void deleteEquipment(@PathVariable long id, HttpServletRequest request) {
        Access.admin(request);
        if (equipment.delete(id) == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "设备不存在");
    }
}

package cn.edu.lab;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class ProjectController {

    public record CategoryForm(@NotBlank @Size(max = 60) String name) {}

    public record ProjectForm(
        @NotBlank @Size(max = 30) String code,
        @NotBlank @Size(max = 100) String name,
        @Positive long categoryId,
        @Positive long labId,
        @Positive long teacherId,
        @NotNull @Size(max = 600) String description
    ) {}

    private final ProjectMapper projects;

    public ProjectController(ProjectMapper projects) {
        this.projects = projects;
    }

    @GetMapping("/api/admin/project-categories")
    public List<Map<String, Object>> categories(HttpServletRequest request) {
        Access.admin(request);
        return projects.categories();
    }

    @Transactional
    @PostMapping({ "/api/admin/project-categories", "/api/admin/project-categories/{id}" })
    public void saveCategory(
        @PathVariable(required = false) Long id,
        @Valid @RequestBody CategoryForm form,
        HttpServletRequest request
    ) {
        Access.admin(request);
        try {
            if (id == null) projects.addCategory(form.name().trim());
            else if (projects.updateCategory(id, form.name().trim()) == 0) throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "项目分类不存在或已归档"
            );
        } catch (DuplicateKeyException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "项目分类名称已存在");
        }
    }

    @Transactional
    @PostMapping(
        path = "/api/admin/project-categories/{id}/delete",
        consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public void deleteCategory(@PathVariable long id, HttpServletRequest request) {
        Access.admin(request);
        try {
            if (projects.deleteCategory(id) == 0) throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "项目分类不存在"
            );
        } catch (DataIntegrityViolationException error) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "请先删除或调整该分类下的项目（含旧归档项目）"
            );
        }
    }

    @GetMapping("/api/admin/project-teachers")
    public List<Map<String, Object>> teachers(HttpServletRequest request) {
        Access.admin(request);
        return projects.teachers();
    }

    @GetMapping("/api/admin/projects")
    public List<Map<String, Object>> adminProjects(HttpServletRequest request) {
        Access.admin(request);
        return projects.projects();
    }

    @GetMapping("/api/projects")
    public List<Map<String, Object>> activeProjects(HttpServletRequest request) {
        Access.user(request);
        return projects.activeProjects();
    }

    @Transactional
    @PostMapping({ "/api/admin/projects", "/api/admin/projects/{id}" })
    public void save(
        @PathVariable(required = false) Long id,
        @Valid @RequestBody ProjectForm form,
        HttpServletRequest request
    ) {
        Access.admin(request);
        if (projects.lockTeacher(form.teacherId()) == null) throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "请选择启用中的教师账号"
        );
        if (projects.lockLab(form.labId()) == null) throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "请选择未删除的实验室"
        );
        if (projects.lockCategory(form.categoryId()) == null) throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "请选择未归档的项目分类"
        );
        try {
            if (id == null) projects.add(form);
            else if (projects.update(id, form) == 0) throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "项目不存在或已归档"
            );
        } catch (DuplicateKeyException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "项目编号已存在");
        }
    }

    @Transactional
    @PostMapping(path = "/api/admin/projects/{id}/delete", consumes = MediaType.APPLICATION_JSON_VALUE)
    public void delete(@PathVariable long id, HttpServletRequest request) {
        Access.admin(request);
        if (projects.delete(id) == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "项目不存在");
    }
}

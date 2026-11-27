package cn.edu.lab;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/users")
public class UserAdminController {

    public record EditForm(
        @NotBlank @Size(max = 40) String name,
        @NotBlank @Size(max = 60) String college,
        @NotNull @Pattern(regexp = "student|teacher|admin") String role
    ) {}

    public record StatusForm(@NotNull Boolean enabled) {}

    private final UserMapper users;

    public UserAdminController(UserMapper users) {
        this.users = users;
    }

    @GetMapping
    public List<UserMapper.ManagedUser> list(HttpServletRequest request) {
        Access.admin(request);
        return users.list();
    }

    @Transactional
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public void create(@Valid @RequestBody AuthController.RegisterForm form, HttpServletRequest request) {
        var actor = Access.admin(request);
        if (
            !"student".equals(form.role()) && !"teacher".equals(form.role()) && !"admin".equals(form.role())
        ) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择有效的账号角色");
        }
        // Hash before taking the write lock shared by administrator account changes.
        String passwordHash = AuthController.hashPassword(form.password());
        lockAdmins(actor.id());
        AuthController.insertAccount(users, form, passwordHash);
    }

    @Transactional
    @PostMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public void update(@PathVariable long id, @Valid @RequestBody EditForm form, HttpServletRequest request) {
        var admins = lockAdmins(Access.admin(request).id());
        requireUser(id);
        if (!"admin".equals(form.role())) requireAnotherAdmin(id, admins);
        if (!"teacher".equals(form.role())) requireUnassignedTeacher(id);
        users.update(id, form.name().trim(), form.college().trim(), form.role());
    }

    @Transactional
    @PostMapping(path = "/{id}/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    public void status(
        @PathVariable long id,
        @Valid @RequestBody StatusForm form,
        HttpServletRequest request
    ) {
        var admins = lockAdmins(Access.admin(request).id());
        requireUser(id);
        if (!form.enabled()) {
            requireAnotherAdmin(id, admins);
            requireUnassignedTeacher(id);
        }
        users.setEnabled(id, form.enabled());
    }

    @Transactional
    @PostMapping(path = "/{id}/delete", consumes = MediaType.APPLICATION_JSON_VALUE)
    public void delete(@PathVariable long id, HttpServletRequest request) {
        var admins = lockAdmins(Access.admin(request).id());
        requireUser(id);
        requireAnotherAdmin(id, admins);
        try {
            users.delete(id);
        } catch (DataIntegrityViolationException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该账号关联业务记录，请停用账号");
        }
    }

    private List<Long> lockAdmins(long actorId) {
        var admins = users.lockActiveAdmins();
        if (!admins.contains(actorId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "管理员权限已变更，请重新登录");
        }
        return admins;
    }

    private void requireUser(long id) {
        if (users.lockUser(id) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "账号不存在");
        }
    }

    private void requireAnotherAdmin(long id, List<Long> admins) {
        if (admins.size() == 1 && admins.contains(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "至少需要保留一位启用的管理员");
        }
    }

    private void requireUnassignedTeacher(long id) {
        if (users.activeProjects(id) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "请先为在用实验项目更换指导教师");
        }
    }
}

package cn.edu.lab;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    public record User(long id, String name, String role) {}

    public record LoginForm(
        @NotBlank @Size(max = 40) String account,
        @NotBlank @Size(max = 72) String password,
        String role,
        boolean remember
    ) {}

    public record RegisterForm(
        @NotBlank @Size(max = 40) String account,
        @NotBlank @Size(max = 40) String name,
        @NotBlank @Size(max = 60) String college,
        @NotBlank @Size(max = 72) String password,
        String role
    ) {}

    private final UserMapper users;
    private static final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();

    public AuthController(UserMapper users) {
        this.users = users;
    }

    @GetMapping("/me")
    public User me(HttpServletRequest request) {
        return Access.current(request);
    }

    @PostMapping("/login")
    public User login(
        @Valid @RequestBody LoginForm form,
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        var account = users.findAccount(form.account().trim());
        if (
            account == null ||
            !account.enabled() ||
            !account.role().equals(form.role()) ||
            form.password().getBytes(StandardCharsets.UTF_8).length > 72 ||
            !passwords.matches(form.password(), account.passwordHash())
        ) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "账号、密码或身份不正确");
        }

        var session = request.getSession();
        request.changeSessionId();
        var user = new User(account.id(), account.name(), account.role());
        session.setAttribute("user", new Access.Login(account.id(), account.version()));
        session.setMaxInactiveInterval(form.remember() ? 7 * 24 * 60 * 60 : 8 * 60 * 60);
        if (form.remember()) {
            response.setHeader(
                "Set-Cookie",
                "JSESSIONID=" +
                    session.getId() +
                    "; Path=/; HttpOnly; SameSite=Lax; Max-Age=604800" +
                    (request.isSecure() ? "; Secure" : "")
            );
        }
        return user;
    }

    @PostMapping("/register")
    public Map<String, String> register(@Valid @RequestBody RegisterForm form) {
        if (!"student".equals(form.role()) && !"teacher".equals(form.role())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择学生或教师");
        }
        insertAccount(users, form, hashPassword(form.password()));
        return Map.of("message", "注册成功，请登录");
    }

    static String hashPassword(String password) {
        if (
            !password.matches("(?=.*[a-zA-Z])(?=.*[0-9]).{8,72}") ||
            password.getBytes(StandardCharsets.UTF_8).length > 72
        ) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "密码需包含字母和数字，至少 8 位");
        }
        return passwords.encode(password);
    }

    static void insertAccount(UserMapper users, RegisterForm form, String passwordHash) {
        try {
            users.insert(
                form.account().trim(),
                form.name().trim(),
                form.college().trim(),
                form.role(),
                passwordHash
            );
        } catch (DuplicateKeyException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该账号已注册");
        }
    }

    @PostMapping("/logout")
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        var session = request.getSession(false);
        if (session != null) session.invalidate();
        response.setHeader(
            "Set-Cookie",
            "JSESSIONID=; Path=/; HttpOnly; SameSite=Lax; Max-Age=0" + (request.isSecure() ? "; Secure" : "")
        );
    }
}

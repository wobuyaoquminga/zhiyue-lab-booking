package cn.edu.lab;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;

@Component
public final class Access extends OncePerRequestFilter {

    record Login(long userId, long version) {}

    private static final String CURRENT_USER = Access.class.getName() + ".currentUser";
    private final UserMapper users;

    public Access(UserMapper users) {
        this.users = users;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getServletPath().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain chain
    ) throws ServletException, IOException {
        var session = request.getSession(false);
        if (session != null && session.getAttribute("user") instanceof Login login) {
            var current = users.findSession(login.userId());
            if (current != null && current.enabled() && current.version() == login.version()) {
                request.setAttribute(
                    CURRENT_USER,
                    new AuthController.User(current.id(), current.name(), current.role())
                );
            } else {
                session.removeAttribute("user");
            }
        }
        chain.doFilter(request, response);
    }

    static AuthController.User current(HttpServletRequest request) {
        return (AuthController.User) request.getAttribute(CURRENT_USER);
    }

    public static AuthController.User user(HttpServletRequest request) {
        var user = current(request);
        if (user == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
        return user;
    }

    public static AuthController.User admin(HttpServletRequest request) {
        var user = user(request);
        if (!"admin".equals(user.role())) throw new ResponseStatusException(
            HttpStatus.FORBIDDEN,
            "仅管理员可以操作"
        );
        return user;
    }
}

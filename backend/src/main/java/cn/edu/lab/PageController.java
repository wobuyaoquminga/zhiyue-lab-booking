package cn.edu.lab;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {

    @GetMapping({
        "/login",
        "/register",
        "/home",
        "/labs",
        "/labs/{id}",
        "/labs/{id}/book",
        "/bookings",
        "/bookings/{id}",
        "/notices",
        "/repairs",
        "/admin",
        "/admin/{page}"
    })
    public String page() {
        return "forward:/index.html";
    }
}

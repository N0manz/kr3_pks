package ru.mirea.legalcrm.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * React Router работает в браузере. При обновлении страницы /requests/... сервер
 * должен вернуть тот же index.html, а маршрут отрисует клиент.
 */
@Controller
public class SpaController {

    @GetMapping({
            "/", "/login", "/change-password", "/profile",
            "/requests", "/requests/{id}", "/clients", "/lawyers",
            "/import", "/analytics", "/admin/users", "/admin/audit"
    })
    public String index() {
        return "forward:/index.html";
    }
}

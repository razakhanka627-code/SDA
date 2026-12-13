package com.driveeasy.crfms;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Adds the logged-in user and unread notification count to every page. */
@ControllerAdvice
public class GlobalAdvice {

    private final UserRepo users;
    private final NotificationRepo notes;

    public GlobalAdvice(UserRepo users, NotificationRepo notes) {
        this.users = users;
        this.notes = notes;
    }

    @ModelAttribute("me")
    public AppUser me(HttpSession s) {
        Object id = s.getAttribute("uid");
        return id == null ? null : users.findById((Long) id).orElse(null);
    }

    @ModelAttribute("unread")
    public long unread(HttpSession s) {
        Object id = s.getAttribute("uid");
        return id == null ? 0 : notes.countUnread((Long) id);
    }
}

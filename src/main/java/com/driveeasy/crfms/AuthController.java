package com.driveeasy.crfms;

import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {

    private final UserRepo users;

    public AuthController(UserRepo users) {
        this.users = users;
    }

    @GetMapping("/login")
    public String loginForm() {
        return "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam String email, @RequestParam String password, HttpSession s, RedirectAttributes ra) {
        AppUser u = users.findByEmail(email.trim().toLowerCase()).orElse(null);
        if (u == null || !u.password.equals(RentalService.hash(password))) {
            ra.addFlashAttribute("err", "Wrong email or password.");
            return "redirect:/login";
        }
        if (!u.active) {
            ra.addFlashAttribute("err", "This account has been disabled by the admin.");
            return "redirect:/login";
        }
        s.setAttribute("uid", u.id);
        return "redirect:/dashboard";
    }

    @GetMapping("/signup")
    public String signupForm() {
        return "signup";
    }

    @PostMapping("/signup")
    public String signup(@RequestParam String name, @RequestParam String email, @RequestParam String password,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dob,
                         RedirectAttributes ra) {
        String mail = email.trim().toLowerCase();
        if (password.length() < 6) {
            ra.addFlashAttribute("err", "Password must be at least 6 characters.");
            return "redirect:/signup";
        }
        if (users.findByEmail(mail).isPresent()) {
            ra.addFlashAttribute("err", "That email is already registered.");
            return "redirect:/signup";
        }
        AppUser u = new AppUser();
        u.name = name.trim(); u.email = mail; u.password = RentalService.hash(password);
        u.role = "CUSTOMER"; u.dob = dob;
        users.save(u);
        ra.addFlashAttribute("msg", "Account created. Please log in.");
        return "redirect:/login";
    }

    @GetMapping("/logout")
    public String logout(HttpSession s) {
        s.invalidate();
        return "redirect:/";
    }

    @GetMapping("/dashboard")
    public String dashboard(HttpSession s) {
        AppUser u = users.findById((Long) s.getAttribute("uid")).orElseThrow();
        switch (u.role) {
            case "ADMIN": return "redirect:/admin";
            case "MANAGER": return "redirect:/manager";
            case "STAFF": return "redirect:/staff";
            case "DRIVER": return "redirect:/driver";
            default: return "redirect:/customer";
        }
    }
}

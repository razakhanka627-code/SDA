package com.driveeasy.crfms;

import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class HomeController {

    private final RentalService svc;
    private final BranchRepo branches;
    private final CategoryRepo categories;
    private final NotificationRepo notes;

    public HomeController(RentalService svc, BranchRepo branches, CategoryRepo categories, NotificationRepo notes) {
        this.svc = svc; this.branches = branches; this.categories = categories; this.notes = notes;
    }

    /** Home page = live search with availability. */
    @GetMapping("/")
    public String index(@RequestParam(required = false) String city,
                        @RequestParam(required = false) Long branchId,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
                        @RequestParam(required = false) Long categoryId,
                        @RequestParam(required = false) Double maxPrice,
                        @RequestParam(required = false) String transmission,
                        Model m) {
        if (start != null && end != null && end.isBefore(start)) {
            m.addAttribute("err", "Return date cannot be before pickup date.");
            end = null;
        }
        List<Vehicle> result = svc.search(city, branchId, start, end, categoryId, maxPrice, transmission);
        m.addAttribute("vehicles", result);
        m.addAttribute("branches", branches.findAll());
        m.addAttribute("categories", categories.findAll());
        m.addAttribute("start", start); m.addAttribute("end", end);
        m.addAttribute("city", city); m.addAttribute("branchId", branchId);
        m.addAttribute("categoryId", categoryId); m.addAttribute("maxPrice", maxPrice);
        m.addAttribute("transmission", transmission);
        m.addAttribute("today", LocalDate.now());
        return "index";
    }

    @GetMapping("/notifications")
    public String notifications(HttpSession s, Model m) {
        AppUser me = svc.me(s);
        m.addAttribute("list", notes.forUser(me.id));
        return "notifications";
    }

    @PostMapping("/notifications/read")
    public String markRead(HttpSession s, RedirectAttributes ra) {
        AppUser me = svc.me(s);
        for (Notification n : notes.forUser(me.id)) { n.seen = true; notes.save(n); }
        return "redirect:/notifications";
    }
}

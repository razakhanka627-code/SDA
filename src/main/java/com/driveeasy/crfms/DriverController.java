package com.driveeasy.crfms;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/driver")
public class DriverController {

    private final RentalService svc;
    private final BookingRepo bookings;
    private final UserRepo users;

    public DriverController(RentalService svc, BookingRepo bookings, UserRepo users) {
        this.svc = svc; this.bookings = bookings; this.users = users;
    }

    @GetMapping({"", "/"})
    public String home(HttpSession s, Model m) {
        AppUser me = svc.me(s);
        m.addAttribute("trips", bookings.forDriver(me.id));
        return "driver/dashboard";
    }

    @PostMapping("/status")
    public String status(HttpSession s, @RequestParam String status, RedirectAttributes ra) {
        AppUser me = svc.me(s);
        if ("ON_TRIP".equals(me.driverStatus)) {
            ra.addFlashAttribute("err", "You are on a trip. Status will update after the vehicle is returned.");
        } else if ("AVAILABLE".equals(status) || "OFF_DUTY".equals(status)) {
            me.driverStatus = status;
            users.save(me);
            ra.addFlashAttribute("msg", "Status updated to " + status + ".");
        }
        return "redirect:/driver";
    }
}

package com.driveeasy.crfms;

import jakarta.servlet.http.HttpSession;
import java.util.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/staff")
public class StaffController {

    private final RentalService svc;
    private final UserRepo users;
    private final BookingRepo bookings;
    private final InvoiceRepo invoices;
    private final ComplaintRepo complaints;
    private final BranchRepo branches;

    public StaffController(RentalService svc, UserRepo users, BookingRepo bookings, InvoiceRepo invoices,
                           ComplaintRepo complaints, BranchRepo branches) {
        this.svc = svc; this.users = users; this.bookings = bookings; this.invoices = invoices;
        this.complaints = complaints; this.branches = branches;
    }

    @GetMapping({"", "/"})
    public String home(Model m) {
        List<Booking> open = bookings.findByStatusIn(List.of("CONFIRMED", "PICKUP_RECORDED", "RENTED"));
        open.sort(Comparator.comparing((Booking b) -> b.startDate));
        Map<Long, List<AppUser>> drivers = new HashMap<>();
        for (Booking b : open)
            if (!b.selfDrive && b.driver == null && "CONFIRMED".equals(b.status)) drivers.put(b.id, svc.availableDrivers(b));
        m.addAttribute("pending", users.findByVerification("PENDING"));
        m.addAttribute("open", open);
        m.addAttribute("drivers", drivers);
        m.addAttribute("customers", users.findByRole("CUSTOMER"));
        m.addAttribute("complaints", complaints.findByStatusOrderByIdDesc("OPEN"));
        m.addAttribute("returned", bookings.findByStatusIn(List.of("RETURNED")));
        return "staff/dashboard";
    }

    @PostMapping("/verify/{id}")
    public String verify(@PathVariable Long id, @RequestParam String decision, RedirectAttributes ra) {
        AppUser c = users.findById(id).orElseThrow();
        boolean ok = "approve".equals(decision);
        c.verification = ok ? "APPROVED" : "REJECTED";
        users.save(c);
        svc.notify(c, ok ? "Your documents were approved. You can now book vehicles."
                         : "Your documents were rejected. Please upload clear, valid documents again.");
        ra.addFlashAttribute("msg", c.name + (ok ? " approved." : " rejected."));
        return "redirect:/staff";
    }

    @PostMapping("/blacklist/{id}")
    public String blacklist(@PathVariable Long id, RedirectAttributes ra) {
        AppUser c = users.findById(id).orElseThrow();
        c.blacklisted = !c.blacklisted;
        users.save(c);
        ra.addFlashAttribute("msg", c.name + (c.blacklisted ? " blacklisted." : " removed from blacklist."));
        return "redirect:/staff";
    }

    @PostMapping("/assign")
    public String assign(@RequestParam Long bookingId, @RequestParam Long driverId, RedirectAttributes ra) {
        try {
            svc.assignDriver(bookingId, driverId);
            ra.addFlashAttribute("msg", "Driver assigned.");
        } catch (IllegalArgumentException ex) {
            ra.addFlashAttribute("err", ex.getMessage());
        }
        return "redirect:/staff";
    }

    @GetMapping("/pickup/{id}")
    public String pickupForm(@PathVariable Long id, Model m) {
        m.addAttribute("b", svc.booking(id));
        return "staff/pickup";
    }

    @PostMapping("/pickup/{id}")
    public String pickup(@PathVariable Long id, @RequestParam int odometer, @RequestParam double fuel,
                         @RequestParam("photo") MultipartFile photo, RedirectAttributes ra) {
        try {
            if (photo.isEmpty()) throw new IllegalArgumentException("Upload a condition photo.");
            svc.recordPickup(id, odometer, fuel, svc.save(photo));
            ra.addFlashAttribute("msg", "Pickup recorded. Waiting for the customer to accept the agreement.");
            return "redirect:/staff";
        } catch (IllegalArgumentException ex) {
            ra.addFlashAttribute("err", ex.getMessage());
            return "redirect:/staff/pickup/" + id;
        }
    }

    @GetMapping("/return/{id}")
    public String returnForm(@PathVariable Long id, Model m) {
        m.addAttribute("b", svc.booking(id));
        m.addAttribute("branches", branches.findAll());
        return "staff/return";
    }

    @PostMapping("/return/{id}")
    public String doReturn(@PathVariable Long id, @RequestParam int odometer, @RequestParam double fuel,
                           @RequestParam(defaultValue = "0") double damage, @RequestParam Long returnBranchId,
                           @RequestParam("photo") MultipartFile photo, RedirectAttributes ra) {
        try {
            Invoice i = svc.processReturn(id, odometer, fuel, damage, svc.save(photo), returnBranchId);
            ra.addFlashAttribute("msg", "Return recorded and invoice generated.");
            return "redirect:/staff/invoice/" + i.booking.id;
        } catch (IllegalArgumentException ex) {
            ra.addFlashAttribute("err", ex.getMessage());
            return "redirect:/staff/return/" + id;
        }
    }

    @GetMapping("/invoice/{bid}")
    public String invoice(@PathVariable Long bid, Model m) {
        m.addAttribute("inv", invoices.forBooking(bid).orElseThrow());
        m.addAttribute("back", "/staff");
        return "invoice";
    }

    @PostMapping("/complaints/{id}")
    public String resolve(@PathVariable Long id, @RequestParam String response, RedirectAttributes ra) {
        Complaint c = complaints.findById(id).orElseThrow();
        c.status = "RESOLVED"; c.response = response;
        complaints.save(c);
        svc.notify(c.customer, "Your complaint was resolved: " + response);
        ra.addFlashAttribute("msg", "Complaint resolved.");
        return "redirect:/staff";
    }
}

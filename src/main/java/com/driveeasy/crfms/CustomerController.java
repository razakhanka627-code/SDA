package com.driveeasy.crfms;

import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/customer")
public class CustomerController {

    private final RentalService svc;
    private final BookingRepo bookings;
    private final UserRepo users;
    private final VehicleRepo vehicles;
    private final BranchRepo branches;
    private final InvoiceRepo invoices;
    private final FeedbackRepo feedback;
    private final ComplaintRepo complaints;

    public CustomerController(RentalService svc, BookingRepo bookings, UserRepo users, VehicleRepo vehicles,
                              BranchRepo branches, InvoiceRepo invoices, FeedbackRepo feedback, ComplaintRepo complaints) {
        this.svc = svc; this.bookings = bookings; this.users = users; this.vehicles = vehicles;
        this.branches = branches; this.invoices = invoices; this.feedback = feedback; this.complaints = complaints;
    }

    @GetMapping({"", "/"})
    public String home(HttpSession s, Model m) {
        AppUser me = svc.me(s);
        m.addAttribute("bookings", bookings.forCustomer(me.id));
        Set<Long> rated = feedback.forCustomer(me.id).stream().map(f -> f.booking.id).collect(Collectors.toSet());
        m.addAttribute("rated", rated);
        return "customer/dashboard";
    }

    // ------------------------------------------------------------ verification
    @GetMapping("/verify")
    public String verifyForm() {
        return "customer/verify";
    }

    @PostMapping("/verify")
    public String verifySubmit(HttpSession s, @RequestParam String cnic, @RequestParam String licenseNo,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate licenseExpiry,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dob,
                               @RequestParam("cnicFile") MultipartFile cnicFile,
                               @RequestParam("licenseFile") MultipartFile licenseFile, RedirectAttributes ra) {
        AppUser me = svc.me(s);
        if (cnicFile.isEmpty() || licenseFile.isEmpty()) {
            ra.addFlashAttribute("err", "Please upload both the CNIC and the driving license images.");
            return "redirect:/customer/verify";
        }
        me.cnic = cnic; me.licenseNo = licenseNo; me.licenseExpiry = licenseExpiry; me.dob = dob;
        me.cnicPath = svc.save(cnicFile); me.licensePath = svc.save(licenseFile);
        me.verification = "PENDING";
        users.save(me);
        svc.notifyRole("STAFF", "New verification request from " + me.name + ".");
        ra.addFlashAttribute("msg", "Documents submitted. Branch staff will review them soon.");
        return "redirect:/customer";
    }

    // ------------------------------------------------------------ booking
    @GetMapping("/book/{vid}")
    public String bookForm(@PathVariable Long vid,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
                           Model m) {
        m.addAttribute("v", vehicles.findById(vid).orElseThrow());
        m.addAttribute("start", start); m.addAttribute("end", end);
        m.addAttribute("branches", branches.findAll());
        m.addAttribute("deposit", RentalService.DEPOSIT);
        m.addAttribute("driverRate", RentalService.DRIVER_RATE);
        m.addAttribute("branchFee", RentalService.BRANCH_FEE);
        m.addAttribute("today", LocalDate.now());
        return "customer/book";
    }

    @PostMapping("/book")
    public String book(HttpSession s, @RequestParam Long vid,
                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
                       @RequestParam String driveType, @RequestParam Long returnBranchId,
                       @RequestParam String cardNumber, RedirectAttributes ra) {
        AppUser me = svc.me(s);
        try {
            Booking b = svc.book(me, vid, start, end, "SELF".equals(driveType), returnBranchId, cardNumber);
            ra.addFlashAttribute("msg", "Booking #" + b.id + " confirmed. Deposit paid (simulated).");
            return "redirect:/customer";
        } catch (IllegalArgumentException ex) {
            ra.addFlashAttribute("err", ex.getMessage());
            return "redirect:/customer/book/" + vid + "?start=" + start + "&end=" + end;
        }
    }

    @PostMapping("/cancel/{id}")
    public String cancel(@PathVariable Long id, HttpSession s, RedirectAttributes ra) {
        AppUser me = svc.me(s);
        Booking b = svc.booking(id);
        try {
            if (!b.customer.id.equals(me.id)) throw new IllegalArgumentException("Not your booking.");
            svc.cancel(b);
            ra.addFlashAttribute("msg", "Booking cancelled.");
        } catch (IllegalArgumentException ex) {
            ra.addFlashAttribute("err", ex.getMessage());
        }
        return "redirect:/customer";
    }

    @PostMapping("/agree/{id}")
    public String agree(@PathVariable Long id, HttpSession s, RedirectAttributes ra) {
        AppUser me = svc.me(s);
        Booking b = svc.booking(id);
        try {
            if (!b.customer.id.equals(me.id)) throw new IllegalArgumentException("Not your booking.");
            svc.acceptAgreement(b);
            ra.addFlashAttribute("msg", "Agreement accepted. The rental has started.");
        } catch (IllegalArgumentException ex) {
            ra.addFlashAttribute("err", ex.getMessage());
        }
        return "redirect:/customer";
    }

    @GetMapping("/invoice/{bid}")
    public String invoice(@PathVariable Long bid, HttpSession s, Model m) {
        AppUser me = svc.me(s);
        Booking b = svc.booking(bid);
        if (!b.customer.id.equals(me.id)) throw new IllegalArgumentException("Not your booking.");
        m.addAttribute("inv", invoices.forBooking(bid).orElseThrow());
        m.addAttribute("back", "/customer");
        return "invoice";
    }

    // ------------------------------------------------------------ feedback & complaints
    @PostMapping("/feedback")
    public String feedback(HttpSession s, @RequestParam Long bookingId, @RequestParam int rating,
                           @RequestParam(required = false) String remarks, RedirectAttributes ra) {
        AppUser me = svc.me(s);
        Booking b = svc.booking(bookingId);
        if (b.customer.id.equals(me.id) && "RETURNED".equals(b.status)) {
            Feedback f = new Feedback();
            f.booking = b; f.customer = me; f.rating = Math.max(1, Math.min(5, rating));
            f.remarks = remarks; f.createdAt = LocalDateTime.now();
            feedback.save(f);
            ra.addFlashAttribute("msg", "Thanks for rating your rental!");
        }
        return "redirect:/customer";
    }

    @GetMapping("/complaints")
    public String complaintsPage(HttpSession s, Model m) {
        AppUser me = svc.me(s);
        m.addAttribute("list", complaints.forCustomer(me.id));
        m.addAttribute("bookings", bookings.forCustomer(me.id));
        return "customer/complaints";
    }

    @PostMapping("/complaints")
    public String complaint(HttpSession s, @RequestParam(required = false) Long bookingId,
                            @RequestParam String details, RedirectAttributes ra) {
        AppUser me = svc.me(s);
        Complaint c = new Complaint();
        c.customer = me; c.details = details; c.createdAt = LocalDateTime.now();
        if (bookingId != null) c.booking = bookings.findById(bookingId).orElse(null);
        complaints.save(c);
        svc.notifyRole("STAFF", "New complaint from " + me.name + ".");
        ra.addFlashAttribute("msg", "Complaint submitted. Staff will respond soon.");
        return "redirect:/customer/complaints";
    }
}

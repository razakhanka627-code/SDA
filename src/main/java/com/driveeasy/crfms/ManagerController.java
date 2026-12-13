package com.driveeasy.crfms;

import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Fleet manager pages (also open to the admin): dashboard, vehicles, maintenance, reports. */
@Controller
@RequestMapping("/manager")
public class ManagerController {

    private final RentalService svc;
    private final VehicleRepo vehicles;
    private final BranchRepo branches;
    private final CategoryRepo categories;
    private final BookingRepo bookings;
    private final InvoiceRepo invoices;
    private final MaintenanceRepo maint;

    public ManagerController(RentalService svc, VehicleRepo vehicles, BranchRepo branches, CategoryRepo categories,
                             BookingRepo bookings, InvoiceRepo invoices, MaintenanceRepo maint) {
        this.svc = svc; this.vehicles = vehicles; this.branches = branches; this.categories = categories;
        this.bookings = bookings; this.invoices = invoices; this.maint = maint;
    }

    @GetMapping({"", "/"})
    public String dashboard(Model m) {
        m.addAllAttributes(svc.stats());
        return "manager/dashboard";
    }

    // ------------------------------------------------------------ vehicles
    @GetMapping("/vehicles")
    public String list(Model m) {
        m.addAttribute("vehicles", vehicles.findByRemovedFalse());
        return "manager/vehicles";
    }

    @GetMapping("/vehicles/new")
    public String newForm(Model m) {
        m.addAttribute("v", new Vehicle());
        m.addAttribute("branches", branches.findAll());
        m.addAttribute("categories", categories.findAll());
        return "manager/vehicle-form";
    }

    @GetMapping("/vehicles/{id}/edit")
    public String editForm(@PathVariable Long id, Model m) {
        m.addAttribute("v", vehicles.findById(id).orElseThrow());
        m.addAttribute("branches", branches.findAll());
        m.addAttribute("categories", categories.findAll());
        return "manager/vehicle-form";
    }

    @PostMapping("/vehicles/save")
    public String save(@RequestParam(required = false) Long id, @RequestParam String plate, @RequestParam String model,
                       @RequestParam Long categoryId, @RequestParam Long branchId, @RequestParam String transmission,
                       @RequestParam double dailyRate, @RequestParam int odometer, @RequestParam double fuelLevel,
                       @RequestParam int serviceEveryKm, @RequestParam("photo") MultipartFile photo,
                       RedirectAttributes ra) {
        Vehicle v = id == null ? new Vehicle() : vehicles.findById(id).orElseThrow();
        if (id == null) { v.lastServiceKm = odometer; v.nextServiceDate = LocalDate.now().plusMonths(6); }
        v.plate = plate.trim(); v.model = model.trim();
        v.category = categories.findById(categoryId).orElseThrow();
        v.branch = branches.findById(branchId).orElseThrow();
        v.transmission = transmission; v.dailyRate = dailyRate; v.odometer = odometer;
        v.fuelLevel = fuelLevel; v.serviceEveryKm = serviceEveryKm;
        String p = svc.save(photo);
        if (p != null) v.photoPath = p;
        vehicles.save(v);
        ra.addFlashAttribute("msg", "Vehicle saved.");
        return "redirect:/manager/vehicles";
    }

    @PostMapping("/vehicles/{id}/remove")
    public String remove(@PathVariable Long id, RedirectAttributes ra) {
        Vehicle v = vehicles.findById(id).orElseThrow();
        if (bookings.countOpen(id) > 0 || "RENTED".equals(v.status)) {
            ra.addFlashAttribute("err", "Cannot remove a vehicle that has open bookings or is rented out.");
        } else {
            v.removed = true;
            vehicles.save(v);
            ra.addFlashAttribute("msg", "Vehicle removed from the fleet.");
        }
        return "redirect:/manager/vehicles";
    }

    // ------------------------------------------------------------ maintenance
    @GetMapping("/maintenance")
    public String maintenance(Model m) {
        m.addAttribute("vehicles", vehicles.findByRemovedFalse());
        m.addAttribute("list", maint.findAllByOrderByIdDesc());
        m.addAttribute("due", svc.dueVehicles());
        return "manager/maintenance";
    }

    @PostMapping("/maintenance/schedule")
    public String schedule(@RequestParam Long vehicleId, @RequestParam String description,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                           @RequestParam(defaultValue = "0") double cost, RedirectAttributes ra) {
        svc.scheduleMaintenance(vehicleId, description, date, cost);
        ra.addFlashAttribute("msg", "Service scheduled.");
        return "redirect:/manager/maintenance";
    }

    @PostMapping("/maintenance/{id}/start")
    public String start(@PathVariable Long id, RedirectAttributes ra) {
        try { svc.startMaintenance(id); ra.addFlashAttribute("msg", "Vehicle is now under maintenance."); }
        catch (IllegalArgumentException ex) { ra.addFlashAttribute("err", ex.getMessage()); }
        return "redirect:/manager/maintenance";
    }

    @PostMapping("/maintenance/{id}/complete")
    public String complete(@PathVariable Long id, RedirectAttributes ra) {
        svc.completeMaintenance(id);
        ra.addFlashAttribute("msg", "Service completed. Vehicle is available again.");
        return "redirect:/manager/maintenance";
    }

    // ------------------------------------------------------------ CSV reports
    @GetMapping("/report.csv")
    public ResponseEntity<byte[]> report(@RequestParam(defaultValue = "revenue") String type) {
        StringBuilder sb = new StringBuilder();
        switch (type) {
            case "rentals":
                sb.append("BookingId,Customer,Vehicle,Start,End,Status\n");
                for (Booking b : bookings.findAll())
                    sb.append(b.id).append(',').append(q(b.customer.name)).append(',').append(q(b.vehicle.plate)).append(',')
                      .append(b.startDate).append(',').append(b.endDate).append(',').append(b.status).append('\n');
                break;
            case "fleet":
                sb.append("Plate,Model,Category,Branch,Status,Odometer,ServiceDue\n");
                for (Vehicle v : vehicles.findByRemovedFalse())
                    sb.append(q(v.plate)).append(',').append(q(v.model)).append(',').append(q(v.category.name)).append(',')
                      .append(q(v.branch.name)).append(',').append(v.status).append(',').append(v.odometer).append(',')
                      .append(svc.isServiceDue(v)).append('\n');
                break;
            default:
                sb.append("InvoiceId,BookingId,Branch,Rent,Driver,LateFine,Fuel,ExtraMileage,Damage,BranchFee,Total,Refund\n");
                for (Invoice i : invoices.findAll())
                    sb.append(i.id).append(',').append(i.booking.id).append(',').append(q(i.booking.pickupBranch.name)).append(',')
                      .append(i.rent).append(',').append(i.driverCharge).append(',').append(i.lateFine).append(',')
                      .append(i.fuelCharge).append(',').append(i.extraMileage).append(',').append(i.damage).append(',')
                      .append(i.branchFee).append(',').append(i.total).append(',').append(i.refund).append('\n');
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + type + "-report.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static String q(String s) {
        return "\"" + (s == null ? "" : s.replace("\"", "\"\"")) + "\"";
    }
}

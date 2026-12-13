package com.driveeasy.crfms;

import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** All business rules of DriveEasy live here (booking, billing, maintenance, notifications, stats). */
@Service
public class RentalService {

    public static final double DRIVER_RATE = 2000;   // per day when a driver is booked
    public static final double FUEL_RATE = 300;      // per litre of fuel shortfall
    public static final double BRANCH_FEE = 3000;    // return to a different branch
    public static final double DEPOSIT = 20000;      // security deposit (simulated payment)
    public static final int DUE_HOUR = 18;           // vehicle is due back at 6 PM on the last day

    final UserRepo users;
    final BranchRepo branches;
    final CategoryRepo categories;
    final VehicleRepo vehicles;
    final BookingRepo bookings;
    final InvoiceRepo invoices;
    final MaintenanceRepo maint;
    final NotificationRepo notes;
    final ComplaintRepo complaints;

    public RentalService(UserRepo users, BranchRepo branches, CategoryRepo categories, VehicleRepo vehicles,
                         BookingRepo bookings, InvoiceRepo invoices, MaintenanceRepo maint,
                         NotificationRepo notes, ComplaintRepo complaints) {
        this.users = users; this.branches = branches; this.categories = categories; this.vehicles = vehicles;
        this.bookings = bookings; this.invoices = invoices; this.maint = maint; this.notes = notes;
        this.complaints = complaints;
    }

    // ---------------------------------------------------------------- helpers
    public static String hash(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            StringBuilder sb = new StringBuilder();
            for (byte x : md.digest(s.getBytes(StandardCharsets.UTF_8))) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public AppUser me(HttpSession s) {
        Object id = s.getAttribute("uid");
        if (id == null) throw new IllegalStateException("Not logged in");
        return users.findById((Long) id).orElseThrow();
    }

    public String save(MultipartFile f) {
        if (f == null || f.isEmpty()) return null;
        try {
            Path dir = Paths.get("uploads");
            Files.createDirectories(dir);
            String orig = f.getOriginalFilename() == null ? "file" : f.getOriginalFilename();
            String ext = orig.contains(".") ? orig.substring(orig.lastIndexOf('.')) : "";
            String name = UUID.randomUUID() + ext.replaceAll("[^A-Za-z0-9.]", "");
            Files.copy(f.getInputStream(), dir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            return "/files/" + name;
        } catch (IOException e) {
            throw new RuntimeException("Could not save file", e);
        }
    }

    public static long days(LocalDate s, LocalDate e) {
        return ChronoUnit.DAYS.between(s, e) + 1;
    }

    public Booking booking(Long id) {
        return bookings.findById(id).orElseThrow(() -> new IllegalArgumentException("Booking not found"));
    }

    // ---------------------------------------------------------------- notifications
    public void notify(AppUser u, String msg) {
        if (u == null) return;
        Notification n = new Notification();
        n.user = u; n.message = msg; n.createdAt = LocalDateTime.now();
        notes.save(n);
    }

    public void notifyOnce(AppUser u, String msg) {
        if (u != null && notes.countSame(u.id, msg) == 0) notify(u, msg);
    }

    public void notifyRole(String role, String msg) {
        for (AppUser u : users.findByRole(role)) notifyOnce(u, msg);
    }

    // ---------------------------------------------------------------- availability & search
    public boolean isAvailable(Vehicle v, LocalDate s, LocalDate e) {
        if (v.removed || "UNDER_MAINTENANCE".equals(v.status)) return false;
        if (bookings.countOverlap(v.id, s, e) > 0) return false;
        return maint.forVehicle(v.id).stream().noneMatch(m -> "SCHEDULED".equals(m.status)
                && m.scheduledDate != null && !m.scheduledDate.isBefore(s) && !m.scheduledDate.isAfter(e));
    }

    public List<Vehicle> search(String city, Long branchId, LocalDate s, LocalDate e, Long catId,
                                Double maxPrice, String trans) {
        return vehicles.findByRemovedFalse().stream()
                .filter(v -> city == null || city.isBlank() || v.branch.city.equalsIgnoreCase(city.trim()))
                .filter(v -> branchId == null || v.branch.id.equals(branchId))
                .filter(v -> catId == null || v.category.id.equals(catId))
                .filter(v -> maxPrice == null || v.dailyRate <= maxPrice)
                .filter(v -> trans == null || trans.isBlank() || v.transmission.equalsIgnoreCase(trans))
                .filter(v -> s == null || e == null || isAvailable(v, s, e))
                .collect(Collectors.toList());
    }

    // ---------------------------------------------------------------- customer rules
    public String eligibility(AppUser c, boolean selfDrive, LocalDate end) {
        if (c.blacklisted) return "Your account has been blacklisted. Please contact the branch.";
        if (!"APPROVED".equals(c.verification)) return "Please upload your CNIC and license and wait for staff approval first.";
        if (selfDrive) {
            if (c.dob == null) return "Add your date of birth in the verification page.";
            if (Period.between(c.dob, LocalDate.now()).getYears() < 21)
                return "Customers under 21 cannot rent a self-drive vehicle. Please book with a driver.";
            if (c.licenseExpiry == null || c.licenseExpiry.isBefore(end))
                return "Your driving license is expired (or expires before the return date). Self-drive is not allowed.";
        }
        return null;
    }

    // ---------------------------------------------------------------- booking
    /** synchronized so two customers can never grab the same vehicle for overlapping dates. */
    public synchronized Booking book(AppUser c, Long vid, LocalDate s, LocalDate e, boolean self,
                                     Long returnBranchId, String card) {
        if (s == null || e == null || s.isBefore(LocalDate.now()) || e.isBefore(s))
            throw new IllegalArgumentException("Choose valid dates (pickup cannot be in the past).");
        String err = eligibility(c, self, e);
        if (err != null) throw new IllegalArgumentException(err);
        if (card == null || card.replaceAll("\\s", "").length() < 12)
            throw new IllegalArgumentException("Enter a (demo) card number to pay the security deposit.");
        Vehicle v = vehicles.findById(vid).orElseThrow(() -> new IllegalArgumentException("Vehicle not found"));
        if (!isAvailable(v, s, e)) throw new IllegalArgumentException("Sorry, this vehicle is not available for those dates.");
        Branch rb = returnBranchId == null ? v.branch : branches.findById(returnBranchId).orElse(v.branch);
        long d = days(s, e);
        double fee = rb.id.equals(v.branch.id) ? 0 : BRANCH_FEE;
        Booking b = new Booking();
        b.customer = c; b.vehicle = v; b.pickupBranch = v.branch; b.returnBranch = rb;
        b.startDate = s; b.endDate = e; b.selfDrive = self; b.status = "CONFIRMED";
        b.deposit = DEPOSIT; b.createdAt = LocalDateTime.now();
        b.estimatedTotal = v.dailyRate * d + (self ? 0 : DRIVER_RATE * d) + fee;
        bookings.save(b);
        if ("AVAILABLE".equals(v.status)) { v.status = "BOOKED"; vehicles.save(v); }
        notify(c, "Booking #" + b.id + " confirmed: " + v.model + " from " + s + " to " + e + ". Deposit paid (simulated).");
        if (!self) notifyRole("STAFF", "Booking #" + b.id + " needs a driver to be assigned.");
        return b;
    }

    public void cancel(Booking b) {
        if (!"CONFIRMED".equals(b.status)) throw new IllegalArgumentException("Only confirmed bookings (before pickup) can be cancelled.");
        b.status = "CANCELLED";
        bookings.save(b);
        releaseVehicle(b.vehicle);
        notify(b.customer, "Booking #" + b.id + " cancelled. Your deposit will be refunded.");
    }

    /** Sets vehicle status back to AVAILABLE (or BOOKED if other open bookings remain). */
    void releaseVehicle(Vehicle v) {
        if ("UNDER_MAINTENANCE".equals(v.status) || "RENTED".equals(v.status)) return;
        v.status = bookings.countOpen(v.id) > 0 ? "BOOKED" : "AVAILABLE";
        vehicles.save(v);
    }

    // ---------------------------------------------------------------- drivers
    public List<AppUser> availableDrivers(Booking b) {
        return users.findByRole("DRIVER").stream()
                .filter(d -> d.active && !"OFF_DUTY".equals(d.driverStatus))
                .filter(d -> bookings.countDriverOverlap(d.id, b.id, b.startDate, b.endDate) == 0)
                .collect(Collectors.toList());
    }

    public void assignDriver(Long bid, Long did) {
        Booking b = booking(bid);
        if (b.selfDrive) throw new IllegalArgumentException("This is a self-drive booking.");
        AppUser d = users.findById(did).orElseThrow(() -> new IllegalArgumentException("Driver not found"));
        if (!"DRIVER".equals(d.role)) throw new IllegalArgumentException("Selected user is not a driver.");
        if ("OFF_DUTY".equals(d.driverStatus) || bookings.countDriverOverlap(d.id, b.id, b.startDate, b.endDate) > 0)
            throw new IllegalArgumentException("That driver is not available for these dates.");
        b.driver = d;
        bookings.save(b);
        notify(d, "New trip: booking #" + b.id + " (" + b.vehicle.model + ") from " + b.startDate + " to " + b.endDate + ".");
        notify(b.customer, "Driver " + d.name + " has been assigned to booking #" + b.id + ".");
    }

    // ---------------------------------------------------------------- pickup
    public void recordPickup(Long bid, int odo, double fuel, String photo) {
        Booking b = booking(bid);
        if (!"CONFIRMED".equals(b.status)) throw new IllegalArgumentException("Pickup can only be recorded for confirmed bookings.");
        if (!b.selfDrive && b.driver == null) throw new IllegalArgumentException("Assign a driver before pickup.");
        b.pickupOdometer = odo; b.pickupFuel = fuel; b.pickupPhoto = photo;
        b.status = "PICKUP_RECORDED";
        bookings.save(b);
        notify(b.customer, "Vehicle condition recorded for booking #" + b.id + ". Please open My Bookings and accept the rental agreement.");
    }

    public void acceptAgreement(Booking b) {
        if (!"PICKUP_RECORDED".equals(b.status)) throw new IllegalArgumentException("Nothing to accept for this booking.");
        b.agreementAccepted = true; b.status = "RENTED"; b.pickupAt = LocalDateTime.now();
        bookings.save(b);
        Vehicle v = b.vehicle;
        v.status = "RENTED"; v.odometer = b.pickupOdometer; v.fuelLevel = b.pickupFuel;
        vehicles.save(v);
        if (b.driver != null) { b.driver.driverStatus = "ON_TRIP"; users.save(b.driver); }
        notify(b.customer, "Agreement accepted. Enjoy your trip! Return by " + b.endDate + " " + DUE_HOUR + ":00.");
    }

    // ---------------------------------------------------------------- return & billing
    public synchronized Invoice processReturn(Long bid, int odo, double fuel, double damage, String photo, Long retBranchId) {
        Booking b = booking(bid);
        if (!"RENTED".equals(b.status)) throw new IllegalArgumentException("Only rented vehicles can be returned.");
        if (odo < b.pickupOdometer) throw new IllegalArgumentException("Return odometer cannot be less than the pickup odometer.");
        Vehicle v = b.vehicle;
        Category c = v.category;
        LocalDateTime now = LocalDateTime.now();
        Branch rb = retBranchId == null ? b.returnBranch : branches.findById(retBranchId).orElse(b.returnBranch);
        long d = days(b.startDate, b.endDate);

        Invoice i = new Invoice();
        i.booking = b;
        i.rent = v.dailyRate * d;
        i.driverCharge = b.selfDrive ? 0 : DRIVER_RATE * d;
        LocalDateTime due = b.endDate.atTime(DUE_HOUR, 0);
        long late = now.isAfter(due) ? Duration.between(due, now).toHours() : 0;
        i.lateHours = (int) late;
        i.lateFine = late * c.lateFinePerHour;
        i.fuelShortfall = Math.max(0, b.pickupFuel - fuel);
        i.fuelCharge = i.fuelShortfall * FUEL_RATE;
        int extra = Math.max(0, (odo - b.pickupOdometer) - c.includedKmPerDay * (int) d);
        i.extraKm = extra;
        i.extraMileage = extra * c.extraKmRate;
        i.damage = Math.max(0, damage);
        i.branchFee = rb.id.equals(b.pickupBranch.id) ? 0 : BRANCH_FEE;
        i.total = i.rent + i.driverCharge + i.lateFine + i.fuelCharge + i.extraMileage + i.damage + i.branchFee;
        i.deposit = b.deposit;
        i.refund = Math.max(0, i.deposit - i.total);
        i.extraDue = Math.max(0, i.total - i.deposit);
        i.createdAt = now;
        invoices.save(i);

        b.returnOdometer = odo; b.returnFuel = fuel; b.returnPhoto = photo;
        b.actualReturn = now; b.returnBranch = rb; b.status = "RETURNED";
        bookings.save(b);

        v.odometer = odo; v.fuelLevel = fuel; v.branch = rb; v.status = "AVAILABLE";
        vehicles.save(v);
        releaseVehicle(v);
        if (b.driver != null) { b.driver.driverStatus = "AVAILABLE"; users.save(b.driver); }
        if (isServiceDue(v)) notifyRole("MANAGER", "Service due for " + v.model + " (" + v.plate + ").");
        notify(b.customer, "Return completed for booking #" + b.id + ". Invoice total Rs " + Math.round(i.total)
                + ", refund Rs " + Math.round(i.refund) + ".");
        return i;
    }

    // ---------------------------------------------------------------- maintenance
    public boolean isServiceDue(Vehicle v) {
        return !v.removed && (v.odometer - v.lastServiceKm >= v.serviceEveryKm
                || (v.nextServiceDate != null && !v.nextServiceDate.isAfter(LocalDate.now())));
    }

    public List<Vehicle> dueVehicles() {
        return vehicles.findByRemovedFalse().stream().filter(this::isServiceDue).collect(Collectors.toList());
    }

    public void scheduleMaintenance(Long vid, String desc, LocalDate date, double cost) {
        Vehicle v = vehicles.findById(vid).orElseThrow(() -> new IllegalArgumentException("Vehicle not found"));
        Maintenance m = new Maintenance();
        m.vehicle = v; m.description = desc; m.scheduledDate = date; m.cost = cost; m.status = "SCHEDULED";
        maint.save(m);
    }

    public void startMaintenance(Long id) {
        Maintenance m = maint.findById(id).orElseThrow();
        Vehicle v = m.vehicle;
        if ("RENTED".equals(v.status)) throw new IllegalArgumentException("Vehicle is currently rented out.");
        m.status = "IN_PROGRESS";
        maint.save(m);
        v.status = "UNDER_MAINTENANCE";
        vehicles.save(v);
    }

    public void completeMaintenance(Long id) {
        Maintenance m = maint.findById(id).orElseThrow();
        Vehicle v = m.vehicle;
        m.status = "DONE"; m.odometerAtService = v.odometer;
        maint.save(m);
        v.lastServiceKm = v.odometer;
        v.nextServiceDate = LocalDate.now().plusMonths(6);
        v.status = "AVAILABLE";
        vehicles.save(v);
        releaseVehicle(v);
    }

    // ---------------------------------------------------------------- scheduled reminders
    @Scheduled(initialDelay = 20000, fixedDelay = 600000)
    public void reminders() {
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        for (Booking b : bookings.findAll()) {
            if ("CONFIRMED".equals(b.status) && (b.startDate.equals(today) || b.startDate.equals(today.plusDays(1))))
                notifyOnce(b.customer, "Pickup reminder: booking #" + b.id + " starts on " + b.startDate + " at " + b.pickupBranch.name + ".");
            if ("RENTED".equals(b.status)) {
                if (b.endDate.equals(today))
                    notifyOnce(b.customer, "Return reminder: booking #" + b.id + " is due today by " + DUE_HOUR + ":00.");
                if (now.isAfter(b.endDate.atTime(DUE_HOUR, 0))) {
                    notifyOnce(b.customer, "Late return: booking #" + b.id + " is overdue. A late fine is charged per hour.");
                    notifyRole("STAFF", "Booking #" + b.id + " (" + b.vehicle.plate + ") is a late return.");
                }
            }
        }
        for (Vehicle v : dueVehicles())
            notifyRole("MANAGER", "Service due for " + v.model + " (" + v.plate + ").");
    }

    // ---------------------------------------------------------------- dashboard statistics
    public boolean isLate(Booking b) {
        return "RENTED".equals(b.status) && LocalDateTime.now().isAfter(b.endDate.atTime(DUE_HOUR, 0));
    }

    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        Map<String, Double> revenue = new LinkedHashMap<>();
        for (Branch br : branches.findAll()) revenue.put(br.name, 0.0);
        for (Invoice i : invoices.findAll())
            revenue.merge(i.booking.pickupBranch.name, i.total, Double::sum);
        List<Booking> all = bookings.findAll();
        m.put("revenue", revenue);
        m.put("totalRevenue", revenue.values().stream().mapToDouble(Double::doubleValue).sum());
        m.put("activeRentals", all.stream().filter(b -> "RENTED".equals(b.status)).count());
        List<Booking> late = all.stream().filter(this::isLate).collect(Collectors.toList());
        m.put("lateRentals", late);

        Map<String, Long> counts = all.stream().filter(b -> !"CANCELLED".equals(b.status))
                .collect(Collectors.groupingBy(b -> b.vehicle.model + " (" + b.vehicle.plate + ")", Collectors.counting()));
        Map<String, Long> top = new LinkedHashMap<>();
        counts.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue(), a.getValue())).limit(5)
                .forEach(e -> top.put(e.getKey(), e.getValue()));
        m.put("mostRented", top);

        List<Vehicle> fleet = vehicles.findByRemovedFalse();
        Map<String, Long> statusCounts = new LinkedHashMap<>();
        for (String st : List.of("AVAILABLE", "BOOKED", "RENTED", "UNDER_MAINTENANCE"))
            statusCounts.put(st, fleet.stream().filter(v -> st.equals(v.status)).count());
        m.put("statusCounts", statusCounts);
        long inUse = statusCounts.get("BOOKED") + statusCounts.get("RENTED");
        m.put("fleetSize", fleet.size());
        m.put("fleetUsage", fleet.isEmpty() ? 0 : Math.round(inUse * 100.0 / fleet.size()));
        m.put("dueVehicles", dueVehicles());
        m.put("scheduledMaintenance", maint.findAllByOrderByIdDesc().stream().filter(x -> !"DONE".equals(x.status)).collect(Collectors.toList()));
        return m;
    }
}

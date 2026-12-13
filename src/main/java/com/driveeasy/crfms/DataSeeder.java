package com.driveeasy.crfms;

import java.time.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/** Inserts demo data the first time the app starts (only when the database is empty). */
@Component
public class DataSeeder implements CommandLineRunner {

    private final UserRepo users; private final BranchRepo branches; private final CategoryRepo categories;
    private final VehicleRepo vehicles; private final BookingRepo bookings; private final InvoiceRepo invoices;
    private final RentalService svc;

    public DataSeeder(UserRepo users, BranchRepo branches, CategoryRepo categories, VehicleRepo vehicles,
                      BookingRepo bookings, InvoiceRepo invoices, RentalService svc) {
        this.users = users; this.branches = branches; this.categories = categories;
        this.vehicles = vehicles; this.bookings = bookings; this.invoices = invoices; this.svc = svc;
    }

    private AppUser user(String name, String email, String pass, String role, Long branchId) {
        AppUser u = new AppUser();
        u.name = name; u.email = email; u.password = RentalService.hash(pass); u.role = role; u.branchId = branchId;
        return users.save(u);
    }

    private Branch branch(String name, String city, String address) {
        Branch b = new Branch(); b.name = name; b.city = city; b.address = address; return branches.save(b);
    }

    private Category cat(String name, double rate, double late, double km) {
        Category c = new Category(); c.name = name; c.dailyRate = rate; c.lateFinePerHour = late; c.extraKmRate = km;
        return categories.save(c);
    }

    private Vehicle car(String plate, String model, Category c, Branch b, String trans, int odo) {
        Vehicle v = new Vehicle();
        v.plate = plate; v.model = model; v.category = c; v.branch = b; v.transmission = trans;
        v.dailyRate = c.dailyRate; v.odometer = odo; v.lastServiceKm = odo - 1500;
        v.nextServiceDate = LocalDate.now().plusMonths(4);
        return vehicles.save(v);
    }

    @Override
    public void run(String... args) {
        if (users.count() > 0) return;

        Branch pesh = branch("Peshawar Main", "Peshawar", "University Road");
        Branch isb = branch("Islamabad Airport", "Islamabad", "New Islamabad Airport");
        Branch lhr = branch("Lahore Gulberg", "Lahore", "Main Boulevard Gulberg");

        Category eco = cat("Economy", 5000, 500, 25);
        Category sedan = cat("Sedan", 8000, 800, 35);
        Category suv = cat("SUV", 15000, 1500, 50);
        Category lux = cat("Luxury", 30000, 3000, 80);
        Category van = cat("Van", 12000, 1200, 45);

        user("Admin", "admin@driveeasy.com", "admin123", "ADMIN", null);
        user("Fleet Manager", "manager@driveeasy.com", "manager123", "MANAGER", null);
        user("Staff Peshawar", "staff@driveeasy.com", "staff123", "STAFF", pesh.id);
        AppUser d1 = user("Driver Gul Khan", "driver1@driveeasy.com", "driver123", "DRIVER", pesh.id);
        user("Driver Imran Ali", "driver2@driveeasy.com", "driver123", "DRIVER", isb.id);

        AppUser c1 = user("Ahmed Customer", "customer@driveeasy.com", "customer123", "CUSTOMER", null);
        c1.dob = LocalDate.of(1999, 5, 10); c1.cnic = "17301-1234567-1"; c1.licenseNo = "PSH-12345";
        c1.licenseExpiry = LocalDate.now().plusYears(3); c1.verification = "APPROVED";
        users.save(c1);
        AppUser c2 = user("Sara New", "sara@driveeasy.com", "customer123", "CUSTOMER", null);
        c2.dob = LocalDate.of(2000, 3, 3); c2.cnic = "17301-7654321-2"; c2.licenseNo = "PSH-54321";
        c2.licenseExpiry = LocalDate.now().plusYears(2); c2.verification = "PENDING";
        users.save(c2);
        AppUser c3 = user("Bilal Young", "bilal@driveeasy.com", "customer123", "CUSTOMER", null);
        c3.dob = LocalDate.now().minusYears(19); c3.cnic = "17301-1111111-3"; c3.licenseNo = "PSH-777";
        c3.licenseExpiry = LocalDate.now().plusYears(1); c3.verification = "APPROVED";
        users.save(c3);

        Vehicle v1 = car("PSH-101", "Suzuki Alto", eco, pesh, "Manual", 12000);
        Vehicle v2 = car("PSH-102", "Suzuki Cultus", eco, pesh, "Manual", 21000);
        Vehicle v3 = car("PSH-201", "Honda City", sedan, pesh, "Automatic", 30000);
        Vehicle v4 = car("ISB-301", "Toyota Corolla", sedan, isb, "Automatic", 18000);
        Vehicle v5 = car("ISB-401", "Toyota Fortuner", suv, isb, "Automatic", 25000);
        Vehicle v6 = car("LHR-402", "Kia Sportage", suv, lhr, "Automatic", 9000);
        Vehicle v7 = car("LHR-501", "Mercedes E-Class", lux, lhr, "Automatic", 7000);
        Vehicle v8 = car("PSH-601", "Toyota Hiace", van, pesh, "Manual", 40000);
        Vehicle v9 = car("LHR-103", "Suzuki Wagon R", eco, lhr, "Manual", 15000);
        Vehicle v10 = car("ISB-202", "Honda Civic", sedan, isb, "Automatic", 45000);
        v10.lastServiceKm = 38000; vehicles.save(v10);   // service due -> shows in alerts

        // two finished rentals with invoices so the dashboards already have revenue data
        history(c1, v3, pesh, 12, 9, true, 2400, 0, 0);
        history(c1, v5, isb, 20, 17, false, 650, 4, 5000);

        // a currently rented, overdue vehicle (shows up as "late rental")
        Booking late = new Booking();
        late.customer = c1; late.vehicle = v1; late.pickupBranch = pesh; late.returnBranch = pesh;
        late.startDate = LocalDate.now().minusDays(3); late.endDate = LocalDate.now().minusDays(1);
        late.selfDrive = true; late.status = "RENTED"; late.deposit = RentalService.DEPOSIT;
        late.estimatedTotal = 15000; late.createdAt = LocalDateTime.now().minusDays(4);
        late.pickupOdometer = 12000; late.pickupFuel = 40.0; late.agreementAccepted = true;
        late.pickupAt = LocalDateTime.now().minusDays(3);
        bookings.save(late);
        v1.status = "RENTED"; vehicles.save(v1);

        svc.reminders();
    }

    private void history(AppUser c, Vehicle v, Branch br, int daysAgoStart, int daysAgoEnd, boolean self,
                         int km, double fuelShort, double damage) {
        Booking b = new Booking();
        b.customer = c; b.vehicle = v; b.pickupBranch = br; b.returnBranch = br;
        b.startDate = LocalDate.now().minusDays(daysAgoStart); b.endDate = LocalDate.now().minusDays(daysAgoEnd);
        b.selfDrive = self; b.status = "RETURNED"; b.deposit = RentalService.DEPOSIT;
        b.createdAt = LocalDateTime.now().minusDays(daysAgoStart + 2);
        b.pickupOdometer = 1000; b.pickupFuel = 40.0; b.returnOdometer = 1000 + km; b.returnFuel = 40 - fuelShort;
        b.agreementAccepted = true; b.actualReturn = LocalDateTime.now().minusDays(daysAgoEnd);
        bookings.save(b);
        long d = RentalService.days(b.startDate, b.endDate);
        Invoice i = new Invoice();
        i.booking = b; i.rent = v.dailyRate * d; i.driverCharge = self ? 0 : RentalService.DRIVER_RATE * d;
        i.fuelShortfall = fuelShort; i.fuelCharge = fuelShort * RentalService.FUEL_RATE; i.damage = damage;
        i.total = i.rent + i.driverCharge + i.fuelCharge + damage;
        i.deposit = b.deposit; i.refund = Math.max(0, i.deposit - i.total); i.extraDue = Math.max(0, i.total - i.deposit);
        i.createdAt = b.actualReturn;
        invoices.save(i);
    }
}

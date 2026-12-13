package com.driveeasy.crfms;

import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final RentalService svc;
    private final BranchRepo branches;
    private final CategoryRepo categories;
    private final VehicleRepo vehicles;
    private final UserRepo users;

    public AdminController(RentalService svc, BranchRepo branches, CategoryRepo categories, VehicleRepo vehicles, UserRepo users) {
        this.svc = svc; this.branches = branches; this.categories = categories; this.vehicles = vehicles; this.users = users;
    }

    @GetMapping({"", "/"})
    public String dashboard(Model m) {
        m.addAllAttributes(svc.stats());
        return "manager/dashboard";
    }

    // ------------------------------------------------------------ branches
    @GetMapping("/branches")
    public String branchList(Model m) {
        m.addAttribute("list", branches.findAll());
        return "admin/branches";
    }

    @PostMapping("/branches/save")
    public String branchSave(@RequestParam(required = false) Long id, @RequestParam String name,
                             @RequestParam String city, @RequestParam String address, RedirectAttributes ra) {
        Branch b = id == null ? new Branch() : branches.findById(id).orElseThrow();
        b.name = name; b.city = city; b.address = address;
        branches.save(b);
        ra.addFlashAttribute("msg", "Branch saved.");
        return "redirect:/admin/branches";
    }

    @PostMapping("/branches/{id}/delete")
    public String branchDelete(@PathVariable Long id, RedirectAttributes ra) {
        boolean used = vehicles.findByRemovedFalse().stream().anyMatch(v -> v.branch.id.equals(id));
        if (used) ra.addFlashAttribute("err", "This branch still has vehicles. Move or remove them first.");
        else { branches.deleteById(id); ra.addFlashAttribute("msg", "Branch deleted."); }
        return "redirect:/admin/branches";
    }

    // ------------------------------------------------------------ categories & rates
    @GetMapping("/categories")
    public String categoryList(Model m) {
        m.addAttribute("list", categories.findAll());
        return "admin/categories";
    }

    @PostMapping("/categories/save")
    public String categorySave(@RequestParam(required = false) Long id, @RequestParam String name,
                               @RequestParam double dailyRate, @RequestParam double lateFinePerHour,
                               @RequestParam double extraKmRate, @RequestParam int includedKmPerDay,
                               @RequestParam(defaultValue = "false") boolean applyToVehicles, RedirectAttributes ra) {
        Category c = id == null ? new Category() : categories.findById(id).orElseThrow();
        c.name = name; c.dailyRate = dailyRate; c.lateFinePerHour = lateFinePerHour;
        c.extraKmRate = extraKmRate; c.includedKmPerDay = includedKmPerDay;
        categories.save(c);
        if (applyToVehicles && id != null)
            for (Vehicle v : vehicles.findByRemovedFalse())
                if (v.category.id.equals(id)) { v.dailyRate = dailyRate; vehicles.save(v); }
        ra.addFlashAttribute("msg", "Category / rates saved.");
        return "redirect:/admin/categories";
    }

    // ------------------------------------------------------------ users
    @GetMapping("/users")
    public String userList(Model m) {
        m.addAttribute("list", users.findAll());
        m.addAttribute("branches", branches.findAll());
        return "admin/users";
    }

    @PostMapping("/users/create")
    public String userCreate(@RequestParam String name, @RequestParam String email, @RequestParam String password,
                             @RequestParam String role, @RequestParam(required = false) Long branchId, RedirectAttributes ra) {
        String mail = email.trim().toLowerCase();
        if (users.findByEmail(mail).isPresent() || password.length() < 6) {
            ra.addFlashAttribute("err", "Email already used, or password shorter than 6 characters.");
            return "redirect:/admin/users";
        }
        AppUser u = new AppUser();
        u.name = name; u.email = mail; u.password = RentalService.hash(password); u.role = role; u.branchId = branchId;
        users.save(u);
        ra.addFlashAttribute("msg", "User created.");
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/toggle")
    public String userToggle(@PathVariable Long id, RedirectAttributes ra) {
        AppUser u = users.findById(id).orElseThrow();
        if ("ADMIN".equals(u.role)) { ra.addFlashAttribute("err", "Admin accounts cannot be disabled here."); }
        else { u.active = !u.active; users.save(u); ra.addFlashAttribute("msg", "Account " + (u.active ? "enabled." : "disabled.")); }
        return "redirect:/admin/users";
    }
}

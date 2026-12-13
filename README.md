# DriveEasy Rentals: Car Rental & Fleet Management System (CRFMS)

Assignment 5, Software Design & Analysis. Ali Raza Khan, 25P-0729, BSCS-3A.

Stack: Java 17+ / Spring Boot 3 (backend), Thymeleaf + Bootstrap (frontend), Spring Data JPA, H2 database (MySQL supported).

## How to run
1. Install JDK 17 or newer and Maven (or open the folder in IntelliJ / VS Code / Eclipse as a Maven project).
2. In this folder run: `mvn spring-boot:run`
3. Open http://localhost:8080
4. Demo data is created automatically on first start. The database is saved in `./data`, uploaded photos in `./uploads`.

To use MySQL instead of H2, edit `src/main/resources/application.properties` (instructions are inside the file).

## Demo logins
| Role | Email | Password |
|---|---|---|
| Admin | admin@driveeasy.com | admin123 |
| Fleet Manager | manager@driveeasy.com | manager123 |
| Branch Staff | staff@driveeasy.com | staff123 |
| Driver | driver1@driveeasy.com | driver123 |
| Customer (verified) | customer@driveeasy.com | customer123 |
| Customer (pending docs) | sara@driveeasy.com | customer123 |
| Customer (under 21) | bilal@driveeasy.com | customer123 |

## Required functionality -> where it is
| # | Requirement | Main code |
|---|---|---|
| 1 | Sign up, login, logout, 5 roles | `AuthController`, `WebConfig` (role guard) |
| 2 | Admin: branches, users, categories, rates | `AdminController`, `templates/admin/*` |
| 3 | Customer verification, under-21 / expired license rule, blacklist | `CustomerController`, `StaffController`, `RentalService.eligibility()` |
| 4 | Fleet management, automatic vehicle status | `ManagerController`, `RentalService` (status changes) |
| 5 | Search, booking, different-branch fee, deposit, cancel, no double booking | `HomeController`, `RentalService.search/book/cancel` |
| 6 | Driver assignment and driver trips/status | `StaffController.assign`, `DriverController` |
| 7 | Pickup photos, fuel, odometer, digital agreement | `StaffController.pickup`, `CustomerController.agree` |
| 8 | Return inspection, billing, refund, invoice | `RentalService.processReturn()`, `invoice.html` |
| 9 | Maintenance schedule, alerts, history, booking block | `ManagerController`, `RentalService` (maintenance) |
| 10 | In-app notifications | `RentalService.notify*`, `reminders()` (scheduled) |
| 11 | Feedback and complaints | `CustomerController`, `StaffController.resolve` |
| 12 | Dashboards and CSV reports | `ManagerController`, `RentalService.stats()` |

## Design principles used
- Single Responsibility: controllers only handle web requests, `RentalService` holds business rules, repositories only talk to the database.
- Abstraction / modularity: one controller and one template folder per role.
- Low coupling: controllers depend on the service and repository interfaces (constructor injection).
- Inheritance / polymorphism: role-based access with a single `AppUser` entity; charge rules come from the vehicle `Category`.

## Billing rules
rent = daily rate x days; driver = Rs 2000/day (if with driver); late fine = full hours late (after 18:00 on the return date) x category fine; fuel shortfall = litres missing x Rs 300; extra mileage = km over (free km per day x days) x category rate; different return branch = Rs 3000; deposit = Rs 20000. Refund = deposit - bill (or extra amount due if the bill is higher).

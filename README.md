# Car Rental Management System

A terminal application built with **Java 21, JDBC, MySQL, and Maven** to manage cars, customers, rentals, and payment records.

## Features

- Manage cars, daily rates, availability, and maintenance status.
- Search available cars by category, fuel type, and transmission.
- Register customers and view rental and payment history.
- Book, return, and cancel rentals with automatic late fees and refund records.
- View revenue, active/overdue rentals, popular categories, and top-earning cars.

## Setup and run

Requires **JDK 21**, **Maven 3.9+**, and a running **MySQL 8.4** server.

1. Clone or download this repository and open a terminal in the project folder.
2. Execute [schema.sql](schema.sql) in MySQL Workbench to create `car_rental_db` and sample data. Run it only on a fresh database.
3. Copy [db.properties.example](db.properties.example) to `db.properties` and enter your MySQL credentials and a strong admin password.
4. Give your MySQL application account `SELECT`, `INSERT`, `UPDATE`, and `DELETE` privileges on `car_rental_db`.
5. Run the application:

```sh
mvn compile exec:java
```

Windows alternative: `.\scripts\Run.ps1` (requires Maven and Java; does not start MySQL).

Default connection settings:

```properties
db.url=jdbc:mysql://127.0.0.1:3306/car_rental_db?sslMode=REQUIRED&connectionTimeZone=Asia/Kolkata
db.user=car_rental
db.password=replace-with-your-password
admin.password=replace-with-a-long-admin-password
```

The connection requires MySQL TLS. Environment variables `DB_URL`, `DB_USER`, `DB_PASSWORD`, and `ADMIN_PASSWORD` override the file. A blank admin password disables admin mode.

Choose **Admin mode**, **Customer mode**, or **Browse available cars** from the main menu. Sample customer: phone `9876500001`, license `MH0120210012345`. Customer mode is intended for attended use; payments are accounting records without a gateway.

## Billing

- Currency: **INR**. Date format: **dd-MM-yyyy**. Timezone: **Asia/Kolkata**.
- Base cost = booked days × daily rate; minimum booking is one day.
- Late fee = extra days × original booked daily rate × 1.5.
- Bookings reserve cars immediately, including future bookings. Early returns retain the base charge.
- Cancellation marks payments refunded; revenue includes only paid payments.

## Project structure

- `src/main/java/com/rental/` — entry point, console menus, models, DAOs, configuration, and authentication.
- `src/test/java/com/rental/` — calculation, database, and console tests.
- `schema.sql` — tables, constraints, and sample data.
- `pom.xml` — Maven build and dependencies.
- `scripts/Run.ps1` — Windows launcher.

## Tests

```sh
mvn test
```

Calculation and date-format tests run by default. Integration tests require `RENTAL_MYSQL_TEST=true`, a fresh `TEST_DB_NAME` matching `car_rental_test_` plus 32 lowercase hexadecimal characters, `TEST_SERVER_URL` without a database, and `DB_URL` containing that name followed by `?` and connection parameters. Use separate test credentials in `DB_USER`/`DB_PASSWORD` with database creation/deletion and trigger privileges: these tests create and drop the test database.

## GitHub upload

Upload `src/`, `scripts/`, `pom.xml`, `schema.sql`, `db.properties.example`, `README.md`, and `.gitignore`. Keep `db.properties`, `.tools/`, `target/`, logs, and IDE files private or excluded. **Browser uploads do not apply `.gitignore`; select files manually.**

Connection issues: check the running MySQL server, credentials, TLS, database privileges, and environment overrides. Java issues: ensure `mvn -version` shows Java 21.

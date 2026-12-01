# Smart Holiday Tour & Group Expense Manager

A Java 21 Swing desktop application backed by MySQL 8.0 and JDBC for managing holiday tour packages, customer bookings with waitlist support, travel groups, shared expense splitting, and member settlements.

---

## Project Overview

**Smart Holiday Tour & Group Expense Manager** combines tour package booking with group trip expense management in a single role-based desktop application:

- **Administrators (`ADMIN`)** can manage tour packages, create bookings for new or existing customers, inspect and cancel bookings, organize travel groups, record shared expenses, track individual member shares, and settle net balances.
- **Customers (`CUSTOMER`)** can register an account, browse active tour packages, book tours, and view or cancel their own bookings.

---

## Features

- **Role-Based Authentication & Registration** (`LoginFrame`, `UserSession`):
  - Login with email and SHA-256 hashed passwords.
  - Self-service customer registration with validation.
- **Live System Dashboard** (`MainDashboard`):
  - Role-aware summary cards showing Active Packages, Total Bookings, Active Groups, and Total Shared Expenses.
- **Tour Packages & Bookings** (`TourPackagesFrame`, `BookingFrame`, `MyBookingsFrame`):
  - Create and browse tour packages with destination, pricing, and capacity details.
  - Automatic capacity checking with waitlist queue support (`booking_queue`).
  - View booking history and handle cancellations.
- **Group Travel & Expense Splitting** (`GroupExpenseFrame`, `GroupMemberFrame`, `SharedExpenseFrame`, `ExpenseSharesFrame`):
  - Create travel groups linked to tour packages and assign confirmed travellers.
  - Record shared group expenses and automatically split shares equally among group members.
  - Track and update individual share statuses (`PAID` / `PENDING`).
- **Settlement Management** (`SettlementFrame`):
  - Calculate net balances across group members and record full or partial settlements.

---

## Technologies

- **Language:** Java 21 (JDK 21)
- **UI Framework:** Java Swing (`javax.swing`, `java.awt`)
- **Database Access:** JDBC
- **Database:** MySQL 8.0
- **JDBC Driver:** MySQL Connector/J
- **Containerization:** Docker Desktop & Docker Compose

---

## Project Structure

```text
HolidayTourBooking/
├── database/
│   └── holiday_booking.sql     # MySQL 8.0 schema dump (12 tables, no user data)
├── src/
│   ├── gui/                    # Java Swing UI frames, DBConnection, UserSession
│   └── DBConnectionTest.java   # Standalone JDBC connectivity test
├── .env.example                # Environment variable template for Docker MySQL
├── .gitignore                  # Excludes .env, bin/, *.class, logs, .classpath, etc.
├── .dockerignore               # Excludes local/dev files from Docker context
├── docker-compose.yml          # MySQL 8.0 container configuration
└── README.md                   # Project documentation
```

---

## Prerequisites

- **Java 21** (JDK 21)
- **Docker Desktop** (with Docker Compose v2+)
- **MySQL Connector/J** `.jar` (on the Eclipse project build path or bundled in the Runnable JAR)
- **Eclipse IDE** (optional, for running or building from source)

---

## Docker MySQL Setup

### 1. Configure Environment Variables

Copy `.env.example` to `.env` in the project root (`HolidayTourBooking/`):

```powershell
Copy-Item .env.example .env
```

Edit `.env` and set strong passwords for `MYSQL_ROOT_PASSWORD` and `MYSQL_PASSWORD`.

- `MYSQL_PORT` defaults to `3307` so Docker MySQL does not conflict with a local MySQL Server running on `3306`.
- If you do not run local MySQL on `3306`, you can set `MYSQL_PORT=3306`.
- **Never commit `.env` to Git** (it is excluded in `.gitignore` and `.dockerignore`).

### 2. Validate and Start the MySQL Container

From the `HolidayTourBooking` directory:

```powershell
docker compose config
docker compose up -d
```

### 3. Database Initialization

On the very first startup, Docker automatically executes `database/holiday_booking.sql` (mounted to `/docker-entrypoint-initdb.d/01-holiday_booking.sql:ro`) to create the `holiday_booking` database and all 12 tables:

`users`, `destinations`, `packages`, `package_destinations`, `itineraries`, `bookings`, `booking_queue`, `trip_groups`, `group_members`, `shared_expenses`, `expense_splits`, `settlements`.

Data is persisted in the named Docker volume `mysql_data`.

Verify the container and tables:

```powershell
docker compose ps
docker exec -i holiday_booking_mysql mysql -u root -p -e "USE holiday_booking; SHOW TABLES;"
```

### 4. Create Your First Admin Account

The schema export intentionally contains no user data. To create an `ADMIN` user for `LoginFrame`, run the following SQL inside MySQL (replacing the placeholders with your own details and a strong password):

```sql
USE holiday_booking;

INSERT INTO users (full_name, email, password_hash, phone, role)
VALUES (
    'System Admin',
    'admin@example.com',
    SHA2('ChooseAStrongPassword', 256),
    '9999999999',
    'ADMIN'
);
```

---

## JDBC Configuration

`src/gui/DBConnection.java` reads database settings from **JVM system properties (`-D...`)** first, then **environment variables**, falling back to defaults where defined:

| Key | Default | Description |
| :--- | :--- | :--- |
| `DB_URL` | *(constructed from host/port/name)* | Full JDBC URL override |
| `DB_HOST` | `localhost` | MySQL host |
| `DB_PORT` | `3306` | MySQL port (use `3307` for default Docker setup) |
| `DB_NAME` | `holiday_booking` | Database name |
| `DB_USER` | `root` | MySQL username |
| `DB_PASSWORD` | *(required, no default)* | MySQL password |

> **Note:** `DB_PASSWORD` is mandatory. The application throws an `IllegalStateException` if it is not provided.

---

## How to Run the Application

The application entry point is `gui.LoginFrame`.

### Option A: Running from Eclipse IDE

1. Ensure MySQL Connector/J is configured on the project's **Java Build Path**.
2. Right-click `src/gui/LoginFrame.java` -> **Run As -> Run Configurations...**
3. Select your `LoginFrame` Java Application configuration.
4. Open the **Environment** tab (or **Arguments -> VM arguments**) and set:
   - `DB_HOST` = `localhost`
   - `DB_PORT` = `3307` (matching `MYSQL_PORT` in `.env`, or `3306` for local MySQL)
   - `DB_NAME` = `holiday_booking`
   - `DB_USER` = `<your MYSQL_USER or root>`
   - `DB_PASSWORD` = `<your password from .env>`
5. Click **Apply** and **Run**.

### Option B: Running the Runnable JAR

Export `gui.LoginFrame` as a Runnable JAR (with MySQL Connector/J packaged), then launch it using JVM system properties:

```powershell
java `
  -DDB_HOST=localhost `
  -DDB_PORT=3307 `
  -DDB_NAME=holiday_booking `
  -DDB_USER=holiday_app `
  -DDB_PASSWORD=your_password_here `
  -jar HolidayTourBooking.jar
```

Or set `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, and `DB_PASSWORD` as environment variables before running `java -jar HolidayTourBooking.jar`.

---

## Stopping and Managing Docker

- **Stop container (keeps database data in `mysql_data`):**
  ```powershell
  docker compose down
  ```
- **Stop container AND delete all stored database data (full reset):**
  ```powershell
  docker compose down -v
  ```

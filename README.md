# BMS — Salon Business Management System

A full-stack **Business Management System (BMS)** built for salon operations, combining a native **Android application** (Java, Material 3) with a **Node.js / Express 5 backend** powered by **Supabase** (PostgreSQL, Auth, Storage) and deployed on **Vercel**.

It streamlines day-to-day retail and service workflows: role-based access, product & service catalogue management with consumable linking, camera barcode scanning, AI-powered SKU generation, POS billing with loyalty coins, SMS-delivered public web invoices with PDF export, customer management, Excel data import/export, and shift-aware employee attendance tracking.

> **Note:** Invoice templates currently contain branding for *Kalimata Family Saloon* and can be customized in `server/views/invoiceWeb/`.

---

## Architecture Overview

```mermaid
flowchart LR
    subgraph Android["Android Client (Java / Material 3)"]
        UI["Activities & Fragments\n(Auth, Catalogue, Billing,\nCustomers, Attendance, Profile, Settings)"]
        Net["Retrofit + OkHttp\n(ApiClient / AppApi)"]
        Scan["ZXing Barcode Scanner"]
        Bio["BiometricPrompt / Keyguard"]
        SMS["Android SmsManager"]
        UI --> Net
        UI --> Scan
        UI --> Bio
        UI --> SMS
    end

    subgraph Server["Backend API (Node.js / Express 5 on Vercel)"]
        API["REST Routers\n/api/auth, /api/catalogue/*,\n/api/billing, /api/attendance"]
        Web["Public Invoice Viewer\n/:billId (Hashids + html2pdf.js)"]
        Cron["Daily Rollover & Year-End Archive\n(/api/attendance/cron-trigger)"]
    end

    subgraph Cloud["External Services"]
        SB[("Supabase\nPostgreSQL · Auth · Storage")]
        Gem["Google Gemini API\n(SKU Generation)"]
        EJS["EmailJS\n(OTP Password Reset)"]
    end

    Net -->|HTTPS / JSON| API
    SMS -->|Invoice Link| Web
    API --> SB
    Web --> SB
    Cron --> SB
    API --> Gem
    API --> EJS
```

---

## Key Features

### 🔐 Authentication, Roles & Security UX
- **Role-based access control** (`admin` and `employee`) backed by Supabase Auth and `profiles`.
- Auto-generated unique employee UID (`user_<hex>`) used for attendance check-in/out.
- **2-step OTP Password Reset** (4-digit OTP stored in Supabase `otps` with 5-minute expiry, sent via EmailJS).
- **Session persistence** via `SharedPreferences` (`SessionManager`) and self-service **account deletion** (safely unlinks invoices before deleting profile & Auth user).
- **Biometric / Device Credential Lock** (`BiometricHelper` via AndroidX `BiometricPrompt` + `KeyguardManager` fallback) protecting sensitive actions such as viewing/editing passwords and exporting user records.

### 📦 Product & Service Catalogue
- Tabbed `ViewPager2` UI for **Products** and **Services** with **500ms debounced search** and **configurable pagination** (5+ items per page adjustable via SeekBar in Settings).
- **Products**:
  - Admin CRUD with inline stock `+/-` adjustment available to both admins and employees.
  - Category management with collapsible/expandable Material chip filtering.
  - `for_sale` toggle to separate retail products from internal/consumable stock.
  - Validation for **SKU** (4–8 uppercase alphanumeric) and **Barcode** (4–20 digits).
  - **Expiry Tracking**: Month/Year picker with automatic `EXPIRED` badge, red card outline, and warning banner in detail view.
- **AI SKU Generation**: One-tap SKU generation powered by Google **Gemini** (`gemini-3.5-flash-lite`) via `POST /api/catalogue/products/generate-sku`.
- **Services**:
  - Admin CRUD with active/inactive toggle.
  - **Linked Consumable Products** (`service_products`): Link products and required quantities to any service; stock is validated and deducted automatically when that service is billed.
- **Barcode Scanning** (`ZXing Android Embedded`):
  - Single-scan mode for product entry/editing.
  - Continuous multi-scan mode for POS billing with beep feedback (`success_beep.wav`), animated checkmark, duplicate-scan toggle, and configurable buffer delay.
- **Bulk Import (Admin)**:
  - Upload `.csv`, `.xlsx`, or `.xls` parsed server-side (`multer`, `papaparse`, `xlsx`).
  - Automatic detection of extra worksheets for **categories** and **service-product links**, column validation, and ID remapping.
  - 3 import modes: **Overwrite**, **Append**, and **Smart Import** (skips duplicates by SKU/Barcode for products or name for services).

### 🧾 POS Billing, Loyalty Coins & Digital Invoices
- Combined debounced autocomplete search across **for-sale products** and **active services**, plus continuous barcode scanning.
- Customer lookup/autocomplete by phone or name, with inline new-customer creation (`+91` default prefix, gender selection).
- Payment mode selector: **Cash**, **Card**, or **UPI**.
- **Configurable Billing Engine** (`billing_config`):
  - **Global discount %** applied store-wide.
  - **Coin earning ratio** (default: ₹50 spent = 1 coin, calculated on final payable total).
  - **Coin redemption ratio** (default: 1 coin = ₹1).
- **Layered Discount Calculation**:
  1. Global store-wide percentage discount.
  2. Coin redemption (`0`, `1/12` or `1/24` of 50% subtotal presets, custom input, or `Max` button — capped at **50% of subtotal** and customer balance).
  3. Manual custom discount.
- Automatic server-side stock deduction for both sold products and consumables linked to billed services.
- **Short Alphanumeric Bill IDs**: Encoded/decoded mathematically via **Hashids** (minimum 6 alphanumeric characters, e.g., `/ujKY3a`).
- **SMS Delivery**: Sends a multipart SMS via `SmsManager` containing the total amount and public web invoice URL.
- **Public Web Invoice Viewer & A4 PDF Export**:
  - `GET /:billId` renders a responsive web receipt with conditional discount and coin rows.
  - `GET /:billId/download` redirects to `/:billId?download=1` to auto-trigger client-side **A4 Tax Invoice PDF** generation via `html2pdf.js` (`window.print()` fallback).

### 👥 Customer Management (CRM)
- Full CRUD screen (`CustomersActivity`) with debounced search by name or phone number.
- Tracks phone, name, gender, and loyalty `coins_balance` with duplicate-phone handling.

### 🕒 Employee Attendance, Scheduling & Fingerprints
- **Public Check-in / Check-out Endpoint** (`POST /api/attendance/mark` using employee `uid`): First tap creates arrival record; second tap records departure and marks `present = true`.
- **Admin Employee Directory** (`AttendanceEmployeesActivity`) linking to individual profiles and calendars.
- **Weekly Summary Card** on `ProfileActivity` showing Mon–Sun attendance status.
- **Interactive Attendance Calendar** (`AttendanceCalendarActivity` via `kizitonwose/Calendar`):
  - Displays the full year with dual arrival/departure indicator dots evaluated against the employee's scheduled shift using a **±20-minute buffer**:
    - 🟢 **Green** — On time (or attended on an off day)
    - 🟡 **Amber/Yellow** — Early arrival or late departure (>20 min)
    - 🔴 **Red** — Late arrival or early departure (>20 min)
    - ⚪ **Grey** — No log / pending departure
  - Tap any day to inspect scheduled shift times and exact check-in/check-out deltas.
- **Shift Schedule Approval Workflow**:
  - Admins can propose weekly schedules (`new_schedule` JSONB) for employees or themselves (other admins are read-only).
  - Employees can **Approve** (promotes to `current_schedule`) or **Reject** pending proposals from their profile.
- **Saved Fingerprint Registry**: View, rename, copy 16-digit ID, and delete registered fingerprint entries from `ProfileActivity` (`template_data` is never returned in list API responses).
- **Automated Daily Rollover & Year-End Archiving**:
  - Runs via **Vercel Cron** (`0 0 * * *` -> `/api/attendance/cron-trigger`) and also via a minute-interval check + startup catch-up on persistent Node hosts.
  - Archives daily present IDs to `year_attendance`. On **December 31**, exports the year's attendance mapped to employee `uid`s as JSON to the Supabase Storage bucket `attendance`, then resets `year_attendance`.

### 📊 Admin Data Export
- Multi-sheet `.xlsx` export generated server-side and saved via Android Storage Access Framework (`OpenDocumentTree`).
- Selectable tables: `users`, `customers`, `invoices`, `products` (+ `Categories` sheet), `services` (+ `Service Products` sheet), and `loyalty_rules`.
- Date range filtering for timestamped tables: All Time, Last Month, Last 3 Months, Last 6 Months, Last Year, or **Custom** (`MaterialDatePicker`).
- Exporting `users` requires biometric/device verification.

---

## Tech Stack

| Layer | Technologies |
|---|---|
| **Android App** | Java 11, Android SDK (`minSdk 28`, `compileSdk 36`, `targetSdk 36`), Material 3 (Dynamic Colors, Edge-to-Edge), ViewPager2, RecyclerView |
| **Android Libraries** | Retrofit 2.11, OkHttp 4.12 (+ Logging Interceptor), Gson 2.11, ZXing Android Embedded 4.3, AndroidX Biometric 1.1, Kizitonwose Calendar 2.10, Country Code Picker (`ccp` 2.7), DocumentFile |
| **Backend Server** | Node.js, Express 5.2, `@supabase/supabase-js` 2.110, CORS, dotenv |
| **Files & Utilities** | `hashids`, `multer`, `papaparse`, `xlsx`, `crypto` (Note: `pdfkit` and `handlebars` are present in `package.json` but active PDF generation is client-side via `html2pdf.js`) |
| **Integrations** | Supabase (PostgreSQL, Auth, Storage), Google Gemini API (`gemini-3.5-flash-lite`), EmailJS (`@emailjs/nodejs`), Vercel (Serverless + Cron) |
| **Web Invoice View** | HTML5, CSS3, Vanilla JS, `html2pdf.js`, `jsPDF` (CDN) |

---

## Project Structure

```text
BMS/
├── database_schema.sql                  # Initial Supabase schema, RLS policies & RPC
├── server/
│   ├── api/
│   │   └── index.js                     # Express entry point, public invoice route & rollover scheduler
│   ├── middleware/
│   │   └── auth.js                      # X-User-Id lookup & requireRole(...) middleware
│   ├── routes/
│   │   ├── auth.js                      # Login, signup, OTP reset, profile CRUD, account deletion
│   │   ├── products.js                  # Products CRUD, categories, stock, CSV/XLSX parse, Gemini SKU
│   │   ├── services.js                  # Services CRUD, linked products, bulk import
│   │   ├── billing.js                   # Config, customers CRUD, invoices, Excel export
│   │   └── attendance.js                # Check-in/out, history, rollover, schedules, fingerprints
│   ├── utils/
│   │   ├── billId.js                    # Hashids alphanumeric invoice ID encoder/decoder
│   │   └── idGenerator.js               # Unique 16-digit numeric fingerprint ID generator
│   ├── views/invoiceWeb/                # Public web invoice UI & hidden A4 PDF export template
│   ├── migration_attendance_overhaul.sql # Schedule columns & fingerprints table migration
│   ├── supabaseClient.js                # Supabase client initialization (IPv4-first DNS)
│   ├── vercel.json                      # Vercel catch-all rewrite & daily midnight cron
│   ├── update_loyalty.js                # Utility script for legacy loyalty_rules seeding
│   ├── clear_db.js                      # Destructive maintenance script to wipe DB & Auth users
│   ├── test_signup.js                   # Local signup test script
│   └── package.json
└── app/BMS/
    ├── app/
    │   ├── build.gradle
    │   └── src/main/
    │       ├── AndroidManifest.xml      # Permissions: INTERNET, CAMERA, SEND_SMS, READ_PHONE_STATE
    │       ├── java/dev/arkaputatunda/bms/
    │       │   ├── ApiClient.java       # Retrofit client & X-User-Id OkHttp interceptor
    │       │   ├── AppApi.java          # Complete REST API interface
    │       │   ├── SessionManager.java  # SharedPreferences session & page size storage
    │       │   ├── BiometricHelper.java # BiometricPrompt + Keyguard + password fallback
    │       │   ├── BarcodeScannerDialog.java # ZXing single & continuous scanner
    │       │   ├── ItemBottomSheet.java # View/Add/Edit sheet for products & services (+ AI SKU)
    │       │   ├── activities/          # Auth, Main, Catalogue, Billing, Customers, Profile,
    │       │   │                        # Settings, AttendanceEmployees, AttendanceCalendar
    │       │   ├── fragments/           # Login, Signup, ResetPassword, Products, Services
    │       │   ├── adapters/            # Cart, CataloguePager, Customer, Employee, Fingerprint,
    │       │   │                        # Product, Service, Search/Customer AutoComplete
    │       │   └── models/              # POJOs for API requests, responses & pagination
    │       └── res/                     # XML layouts, menus, drawables, raw/success_beep.wav
    └── gradle/libs.versions.toml        # Version catalog
```

---

## REST API Reference

### Health & Public Invoice Viewer
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/` | Public | Health check (`{ success: true, message: "Server is working" }`) |
| `ALL` | `/:billId` | Public | Renders web invoice by Hashids `bill_id` (or numeric ID fallback) |
| `ALL` | `/:billId/download` | Public | Redirects to `/:billId?download=1` to auto-trigger PDF download |

### Auth (`/api/auth`)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `POST` | `/login` | Public | Sign in with email/password; returns Supabase auth payload + profile |
| `POST` | `/signup` | Public | Register user, generate `user_<hex>` UID, insert profile |
| `POST` | `/logout` | Public | Logout stub (client clears session) |
| `POST` | `/forgot-password` | Public | Generate 4-digit OTP (5-min expiry) and send via EmailJS |
| `POST` | `/reset-password` | Public | Verify OTP and update password in Auth & `profiles` |
| `GET` | `/profile` | Auth (`?id=` Admin) | Fetch own profile (or another user's profile as admin) |
| `PUT` | `/profile` | Auth (other users Admin) | Update full name, email, password, or UID |
| `DELETE` | `/account` | Auth | Unlink invoices, delete profile, and delete Auth user |

### Catalogue (`/api/catalogue`)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/products` | Auth | Paginated list (`page`, `pageSize`, `search`, `for_sale`, `category`, `all`) |
| `POST` | `/products` | Admin | Create product and link category |
| `PUT` | `/products/:id` | Admin / Employee | Admins edit all fields; employees can only update `stock_count` |
| `PATCH` | `/products/:id/stock` | Admin / Employee | Update product `stock_count` |
| `DELETE` | `/products/:id` | Admin | Delete product and clean up category references |
| `DELETE` | `/products` | Admin | Bulk delete all products (and `service_products` links) |
| `GET` | `/products/categories` | Auth | List all category names |
| `POST` | `/products/categories/import` | Admin | Upsert/merge category-to-product mappings |
| `POST` | `/products/bulk-import` | Admin | Server-side CSV/XLSX product import |
| `POST` | `/products/parse-file` | Admin | Parse CSV/XLSX into normalized `items`, `links`, and `categories` JSON |
| `POST` | `/products/generate-sku` | Auth | Generate 4–8 char SKU using Google Gemini API |
| `GET` | `/services` | Auth | Paginated list with embedded `service_products` (`page`, `pageSize`, `search`, `all`) |
| `POST` | `/services` | Admin | Create service with optional linked products |
| `PUT` | `/services/:id` | Admin | Update service and replace linked products |
| `DELETE` | `/services/:id` | Admin | Delete service |
| `DELETE` | `/services` | Admin | Bulk delete all services and `service_products` links |
| `POST` | `/services/bulk-import` | Admin | Server-side CSV/XLSX service import |

### Billing & Export (`/api/billing`)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/config` | Auth | Fetch global billing & loyalty coin settings |
| `PUT` | `/config` | Admin | Update `coin_earning_ratio`, `coin_redemption_ratio`, `global_discount_percent` |
| `GET` | `/customers` | Auth | List all customers |
| `GET` | `/customers/search?q=` | Auth | Case-insensitive search by phone or name |
| `GET` | `/customers/id/:id` | Auth | Get customer details + billing config |
| `POST` | `/customers` | Auth | Create customer |
| `PUT` | `/customers/:id` | Auth | Update customer details / coin balance |
| `DELETE` | `/customers/:id` | Auth | Delete customer |
| `POST` | `/invoices` | Auth | Create invoice, compute discounts/coins, deduct stock, generate Hashids `bill_id` |
| `POST` | `/export` | Admin | Generate multi-sheet `.xlsx` export with optional date filtering |

### Attendance, Schedules & Fingerprints (`/api/attendance`)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `POST` | `/mark` | Public | Check in or check out using employee `uid` |
| `GET` | `/employees` | Admin | List all staff profiles and schedules |
| `GET` | `/user/:userId/week` | Self / Admin | Present ISO dates (`yyyy-MM-dd`) for current Mon–Sun week |
| `GET` | `/user/:userId/history` | Self / Admin | Fetch `current_schedule` and all arrival/departure logs |
| `GET` / `POST` | `/cron-trigger` | Cron / Public | Trigger daily rollover to `year_attendance` (and Dec 31 storage archive) |
| `PUT` | `/schedule/:userId` | Admin (not other admins) | Propose weekly shift schedule (`new_schedule`) |
| `POST` | `/schedule/approve` | Auth | Accept own pending schedule (`new_schedule` -> `current_schedule`) |
| `POST` | `/schedule/reject` | Auth | Reject and clear own pending schedule |
| `GET` | `/fingerprints` | Auth | List own registered fingerprints (excludes `template_data`) |
| `POST` | `/fingerprints` | Auth (or Admin for others) | Register fingerprint template with unique 16-digit numeric ID |
| `PUT` | `/fingerprints/:id/rename` | Owner / Admin | Rename fingerprint |
| `DELETE` | `/fingerprints/:id` | Owner / Admin | Delete fingerprint |

---

## Database Schema Notes

`database_schema.sql` contains the foundational schema (`profiles`, `products`, `services`, `customers`, `invoices`, `invoice_items`, `loyalty_rules`, RLS policies, and the `update_stock_count` RPC), and `server/migration_attendance_overhaul.sql` adds `profiles.current_schedule`, `profiles.new_schedule`, and the `fingerprints` table.

Because the app evolved beyond the initial SQL file, the live backend also expects the following tables/columns in Supabase:
- **Additional tables**: `categories` (`id`, `name`, `product_ids`), `service_products` (`service_id`, `product_id`, `quantity`), `billing_config` (`id=1`, `coin_earning_ratio`, `coin_redemption_ratio`, `global_discount_percent`), `otps` (`email`, `otp`, `created_at`), `daily_attendance` (`id`, `profile`, `arrived_at`, `departed_at`, `present`), `year_attendance` (`serial_no`, `date`, `attendance`).
- **Additional columns**:
  - `profiles`: `email`, `password`, `uid`, `current_schedule` (JSONB), `new_schedule` (JSONB)
  - `products`: `expiry_at`
  - `customers`: `gender`, `coins_balance`
  - `invoices`: `bill_id`, `items` (JSONB), `percentage_discount`, `coin_discount`, `additional_discount`, `customer_name`, `customer_phone`, `coins_log`

---

## Setup & Installation

### 1. Environment Variables (`server/.env`)

Create a `.env` file inside `server/` with the variables referenced by the backend:

```env
PORT=8080
NODE_ENV=development

# Supabase
SUPABASE_URL=your_supabase_project_url
SUPABASE_KEY=your_supabase_anon_key
SUPABASE_SECRET=your_supabase_service_role_key

# EmailJS (OTP Password Reset)
EMAILJS_SERVICE_ID=your_emailjs_service_id
EMAILJS_TEMPLATE_ID=your_emailjs_template_id
EMAILJS_PUBLIC_KEY=your_emailjs_public_key
EMAILJS_PRIVATE_KEY=your_emailjs_private_key

# Google Gemini (AI SKU Generation)
GEMINI_API_KEY=your_gemini_api_key

# Hashids salt for invoice URLs (optional, has a built-in default fallback)
INVOICE_HASH_SALT=your_custom_invoice_salt
```

### 2. Run the Backend Locally

```bash
cd server
npm install
npm start
```

The server listens on `0.0.0.0:8080` (or `PORT`).

For deploying to **Vercel**, `server/vercel.json` is preconfigured to route all traffic to `/api` and trigger `/api/attendance/cron-trigger` daily at midnight UTC (`0 0 * * *`). Set the environment variables above in your Vercel project settings.

### 3. Build & Run the Android App

1. Open `app/BMS` in **Android Studio**.
2. Point `BASE_URL` in `app/BMS/app/src/main/java/dev/arkaputatunda/bms/ApiClient.java` to your backend URL:
   - Production Vercel deployment (default): `https://saloon-bms-server.vercel.app/`
   - Local device testing over USB: set `http://127.0.0.1:8080/` and run:
     ```bash
     adb reverse tcp:8080 tcp:8080
     ```
3. Sync Gradle and build/run on a physical device or emulator running **Android 9.0 (API 28)** or higher.
   *(Tip: Barcode scanning and SMS delivery require a physical device with camera/SIM permissions for full testing.)*

---

## Security & Maintenance Notes

This repository is currently built as an MVP/internal business tool. Before using it in a hardened public production environment, consider addressing:
1. **Token-based Auth**: `server/middleware/auth.js` currently authenticates requests using the `X-User-Id` header rather than verifying a signed Supabase JWT (`Authorization: Bearer <token>`).
2. **Password Handling**: User passwords are stored in plaintext in `profiles`, returned on login/profile fetch, and cached in `SharedPreferences` (the AES helpers in `routes/auth.js` are currently unused). Remove plaintext storage and switch to standard Supabase Auth flows.
3. **Public Endpoints**: `POST /api/attendance/mark` and `/api/attendance/cron-trigger` are currently unauthenticated—add a device/API key or Vercel cron secret check.
4. **Hardcoded Defaults**: `BASE_URL` in `ApiClient.java` and salon details in `views/invoiceWeb/index.html` are hardcoded; externalize them for multi-tenant or open-source reuse.
5. **Maintenance Script**: Avoid running `server/clear_db.js` unless you intend to wipe all database tables and Supabase Auth users.

---

## License

Backend `package.json` specifies the **ISC** license. Add a root `LICENSE` file if distributing publicly.
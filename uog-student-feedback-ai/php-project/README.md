# UoG Student Feedback AI — PHP + MySQL Web Project

Complete **PHP 8+ and MySQL (`PDO`)** web application for the **University of Gondar Student Feedback, Machine Learning & Decision Support AI** system, located in `php-project/`.

> **Important Note About AI Studio Preview**: Because this AI Studio workspace uses the **Android project template**, the right-side preview panel always runs the Android APK emulator. To run this **website** in a browser:
> - **Run locally / on web hosting**: Export the project ZIP from AI Studio, copy the `php-project/` folder into XAMPP `htdocs/` (or any PHP 8.1+ & MySQL/MariaDB server), and open it in Chrome/Edge.
> - **Preview directly inside AI Studio**: Start a **new Web project** in AI Studio (instead of an Android project) so the preview panel uses a browser instead of an Android emulator.

## Features
- **Bilingual UI (English & አማርኛ)** with instant language switching
- **Machine Learning Engine (`includes/ml_engine.php`)**:
  - Bilingual English/Amharic **Multinomial Naive Bayes** sentiment classifier trained on curated seeds + live MySQL records
  - **TF-IDF + Cosine Similarity** recurring issue clustering
  - **Weighted Linear Regression** department satisfaction risk forecasting & negative spike alerts
  - Live client-side bilingual ML preview while typing feedback
- **Gemini AI Integration (`includes/gemini_service.php`)**:
  - Bilingual sentiment analysis (`gemini-2.5-flash` with `gemini-2.5-flash-lite` fallback)
  - Executive decision support recommendation generator (`decisions.php`)
  - Interactive **ML & Gemini AI Insights Assistant (`ai_insights.php`)** for staff Q&A grounded in live database records
- **5-Role Access Control (RBAC)**: Student, Lecturer, Department Head, College Administrator, System Administrator
- **Secure Authentication & Isolation**: `password_hash` / `password_verify`, HTTP-only sessions, CSRF tokens, PDO prepared statements, and identity-separated anonymous submissions (`feedback` vs `feedback_history`)
- **Exports & Admin Console**: UTF-8 BOM Excel CSV export, printable reports, institutional structure CRUD, demo dataset seeder, user role management, announcements, and audit logs

## Quick Setup (XAMPP / Laragon / Local PHP)
1. **Create the Database**:
   - Open phpMyAdmin or MySQL CLI and import `schema.sql` (creates `uog_feedback_db` with `utf8mb4` support for Amharic).
2. **Configure Environment**:
   - Copy `.env.example` to `.env`:
     ```bash
     cp .env.example .env
     ```
   - Fill in `DB_HOST`, `DB_NAME`, `DB_USER`, `DB_PASS`, and your `GEMINI_API_KEY`.
   - Keep `.env` private (never commit it to git).
3. **Run in Browser**:
   - **Option A (PHP built-in server)**:
     ```bash
     cd php-project
     php -S localhost:8000
     ```
     Then open `http://localhost:8000`.
   - **Option B (XAMPP / WAMP)**:
     Copy `php-project` into `C:\xampp\htdocs\uog-feedback` and open `http://localhost/uog-feedback/`.
4. **Admin Bootstrap**:
   - Register using the email in `ADMIN_BOOTSTRAP_EMAIL` (default `amantoper6@gmail.com`) to receive initial `SYSTEM_ADMIN` privileges.

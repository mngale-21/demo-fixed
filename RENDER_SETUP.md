# Render Free setup

Connect this repository to Render as a **Web Service** and select the included `render.yaml` blueprint. Set these variables in Render's Environment page (never commit their values):

- `DATABASE_URL`: complete MySQL/TiDB JDBC URL, including TLS/query options.
- `DB_USERNAME` and `DB_PASSWORD`: database credentials.
- `MAIL_USERNAME`: the Gmail account used for reset emails.
- `MAIL_PASSWORD`: a Gmail App Password (not the normal Gmail password).
- `GEMINI_API_KEY`: Google AI Studio key for the in-app assistant. It is optional at boot, but required for live Gemini answers; never commit it to Git.
- `GEMINI_MODEL`: optional model name (default `gemini-2.5-flash`); keep it aligned with the models enabled for your Google AI Studio key.
- `APP_PUBLIC_URL`: the public Render URL, for example `https://amateur-school-system.onrender.com`.
- `INITIAL_ADMIN_USERNAME`, `INITIAL_ADMIN_PASSWORD` (8+ characters) and `INITIAL_ADMIN_EMAIL`: used once to create the first admin when the database is empty. Remove or rotate the password after first login.
- `INITIAL_STUDENT_USERNAME` and `INITIAL_STUDENT_PASSWORD` (8+ characters): optional demo student account, created only when that username is absent.

On first boot Hibernate creates/updates `subjects`, `school_classes`, `class_subjects`, attendance/result columns and tenant fields with `ddl-auto=update`. The admin subject page seeds the compulsory TIE 2023 Form I-IV catalogue (Mathematics, Kiswahili, English Language, Business Studies, Geography and History of Tanzania and Ethics) and the listed elective catalogue; schools can add their own codes using `CODE | Subject name`. Creating a class assigns the compulsory subjects automatically. In the admin page, choose a class and tick/un-tick all subjects in one checklist; each change is saved immediately without navigating away, and students/teachers read the active mapping on their next request. If the database is empty, the three `INITIAL_ADMIN_*` variables create the first admin once; then add Form 1A/Form 1B (or any stream) and register students into a class (the Excel upload accepts an optional fifth `Class` column). Students automatically see the active subjects assigned to their class on their dashboard.

The admin dashboard keeps the class overview compact: click a class row to expand its student count, class teacher and active subjects. The class registration form intentionally leaves the teacher blank; the teacher is assigned when the teacher account is created.

Teacher accounts do not require the admin to invent a password. The admin enters the teacher's email and submits the invite; the system creates a random non-login placeholder and emails a one-time `/reset_password?token=...` link valid for 24 hours. The teacher chooses a password on that page and can then log in. This requires the Gmail SMTP settings (`MAIL_USERNAME` and `MAIL_PASSWORD`, using a Gmail App Password) to be present in Render.

Role boundaries and reports: the school admin is read-only for academic records. `/admin/results_dashboard` shows class pass rate, average marks, grade totals and individual-student summaries; `/admin/attendance_dashboard` shows class/student attendance percentages and low-attendance filters. Both pages can download a filtered PDF. Only the assigned class teacher can post results and daily attendance, and teacher pages include the same date/student filters plus class PDF reports.

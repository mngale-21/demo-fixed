# Render Free setup

Connect this repository to Render as a **Web Service** and select the included `render.yaml` blueprint. Set these variables in Render's Environment page (never commit their values):

- `DATABASE_URL`: complete MySQL/TiDB JDBC URL, including TLS/query options.
- `DB_USERNAME` and `DB_PASSWORD`: database credentials.
- `MAIL_USERNAME`: the Gmail account used for reset emails.
- `MAIL_PASSWORD`: a Gmail App Password (not the normal Gmail password).
- `GEMINI_API_KEY`: optional; without it the in-app assistant shows a setup message.
- `GEMINI_MODEL`: optional model name (default `gemini-2.5-flash`); keep it aligned with the models enabled for your Google AI Studio key.
- `APP_PUBLIC_URL`: the public Render URL, for example `https://amateur-school-system.onrender.com`.
- `INITIAL_ADMIN_USERNAME`, `INITIAL_ADMIN_PASSWORD` (8+ characters) and `INITIAL_ADMIN_EMAIL`: used once to create the first admin when the database is empty. Remove or rotate the password after first login.
- `INITIAL_STUDENT_USERNAME` and `INITIAL_STUDENT_PASSWORD` (8+ characters): optional demo student account, created only when that username is absent.

On first boot Hibernate creates the new `subjects`, `school_classes` and added tenant/result columns with `ddl-auto=update`. If the database is empty, the three `INITIAL_ADMIN_*` variables create the first admin once; then open **Subjects & Classes** to add subjects, classes and teachers.

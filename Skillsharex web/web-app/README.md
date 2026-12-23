# SkillShareX Web Application

Official React-based web client for **SkillShareX**, sharing the existing PHP REST API backend and MySQL database with the SkillShareX Android application.

## Technology Stack

- React.js 18
- Vite 6
- TypeScript 5
- Tailwind CSS 3 (Android Material 3 Light & Dark Mode tokens)
- React Router DOM 6
- Axios
- Lucide React

## Prerequisites

1. **Node.js LTS** (v18+ or v20+) with `npm`
   ```powershell
   winget install OpenJS.NodeJS.LTS
   ```
   Verify after reopening your terminal:
   ```powershell
   node -v
   npm -v
   ```
2. **XAMPP Apache + MySQL** running with the `skillsharex` database (migrations v2–v10 applied).
3. **Verify Apache serves the backend at `http://localhost/skillsharex_backend`**:
   - On this machine, `C:\xampp\htdocs\skillsharex_backend` was found pointing to `C:\Users\janag\Downloads\skillsharex_backend-main\skillsharex_backend-main` (returning `404`).
   - Repoint it to `D:\skillsharex_backend\skillsharex_backend` (run in an elevated PowerShell/CMD if required):
     ```cmd
     rmdir "C:\xampp\htdocs\skillsharex_backend"
     mklink /J "C:\xampp\htdocs\skillsharex_backend" "D:\skillsharex_backend\skillsharex_backend"
     ```
   - Test: open `http://localhost/skillsharex_backend/api/dashboard/online_mentors.php` — it should return JSON.

## Local Development

```bash
cd web-app
npm install
npm run dev
```

Open `http://localhost:5173`. During development, `vite.config.ts` proxies `/api` and `/uploads` to `VITE_PROXY_TARGET` (default `http://localhost/skillsharex_backend`), avoiding browser CORS errors without modifying the existing PHP backend.

## Production Build

```bash
npm run build
npm run preview
```

### Production CORS Configuration

If the built `dist/` site is hosted on a different origin from the PHP backend, enable CORS headers on the PHP backend (scoped to your deployed web origin):

```php
header("Access-Control-Allow-Origin: https://your-web-domain.example");
header("Access-Control-Allow-Methods: GET, POST, OPTIONS");
header("Access-Control-Allow-Headers: Content-Type, Authorization");
if ($_SERVER['REQUEST_METHOD'] === 'OPTIONS') {
    http_response_code(204);
    exit;
}
```

Then set `VITE_API_BASE_URL` and `VITE_MEDIA_BASE_URL` in `.env` before running `npm run build`.

## Important Notes

- **Authentication Limitation**: The existing PHP backend does not implement JWT or server-side session cookies; it trusts the client-supplied `user_id` parameter. This web app mirrors the existing Android contract using `localStorage` for local/college demonstration. Before any public internet deployment, add server-side PHP sessions or JWT authentication to the backend.
- **Excluded Modules**: Discontinued Sessions, Subscriptions (no backend), Mentorship Requests (dummy data in Android), Voice/Video Calling (no signaling backend), and incomplete 1-to-1 Chat are intentionally excluded.

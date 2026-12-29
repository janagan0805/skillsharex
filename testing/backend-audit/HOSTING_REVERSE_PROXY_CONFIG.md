# SkillShare X — Proposed Same-Origin Reverse Proxy Hosting Configuration

> **Status:** Proposed production default (documentation only — **no domain assumed, nothing deployed**).

## Why Same-Origin Reverse Proxy?
Serving the React SPA (`/`) and proxying the PHP backend (`/api`, `/uploads`) under **one origin** (`https://<YOUR_DOMAIN>`) gives you:
- **`HttpOnly; Secure; SameSite=Lax` cookies** work natively without cross-site `SameSite=None` complexity.
- **Zero CORS preflight overhead** for Website browser requests (`VITE_API_BASE_URL` and `VITE_MEDIA_BASE_URL` remain **empty** at build time).
- **Consistent security headers** and single TLS certificate termination at the reverse proxy.
- **No unnecessary CORS edits** across the 47 unwired Website-called PHP endpoints.

*(If you ever switch to separate-origin hosting such as `app.<domain>` → `api.<domain>`, you must wire `config/cors.php` into all 53 Website-called endpoints via `config/config.php` + `config/db.php`, set explicit `CORS_ALLOWED_ORIGINS`, never use `*`, and configure `SameSite=None; Secure`.)*

---

## 1. Website Production Build Environment

```env
# Leave empty so Axios uses same-origin /api and /uploads paths
VITE_API_BASE_URL=
VITE_MEDIA_BASE_URL=
```

```bash
cd "Skillsharex web/web-app"
npm run build
# Deploy dist/ as the static document root on the reverse proxy
```

---

## 2. Nginx Reverse Proxy Template

```nginx
server {
    listen 443 ssl http2;
    server_name <YOUR_DOMAIN>;

    # TLS certificates managed by your hosting provider / Let's Encrypt
    ssl_certificate     /etc/ssl/certs/<YOUR_CERT>.pem;
    ssl_certificate_key /etc/ssl/private/<YOUR_KEY>.pem;

    # Static React SPA build
    root /var/www/skillsharex-web/dist;
    index index.html;

    # Security headers (enable HSTS once HTTPS is verified)
    add_header X-Content-Type-Options "nosniff" always;
    add_header X-Frame-Options "DENY" always;
    add_header Referrer-Policy "strict-origin-when-cross-origin" always;
    add_header Strict-Transport-Security "max-age=31536000; includeSubDomains" always;

    # Proxy PHP REST API
    location ^~ /api/ {
        proxy_pass http://<PHP_BACKEND_INTERNAL_HOST>/skillsharex_backend/api/;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header Authorization $http_authorization;
        proxy_cookie_path /skillsharex_backend/ /;
        proxy_read_timeout 45s;
        client_max_body_size 12m;
    }

    # Proxy uploaded media (static only; PHP execution disabled on backend uploads/.htaccess)
    location ^~ /uploads/ {
        proxy_pass http://<PHP_BACKEND_INTERNAL_HOST>/skillsharex_backend/uploads/;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-Proto $scheme;
        add_header X-Content-Type-Options "nosniff" always;
        client_max_body_size 12m;
    }

    # SPA client-side routing fallback
    location / {
        try_files $uri $uri/ /index.html;
    }
}
```

---

## 3. Apache (`mod_proxy` + `mod_rewrite`) Template

```apache
<VirtualHost *:443>
    ServerName <YOUR_DOMAIN>
    DocumentRoot /var/www/skillsharex-web/dist

    SSLEngine on
    SSLCertificateFile    /etc/ssl/certs/<YOUR_CERT>.pem
    SSLCertificateKeyFile /etc/ssl/private/<YOUR_KEY>.pem

    RequestHeader set X-Forwarded-Proto "https"
    ProxyPreserveHost On
    ProxyRequests Off

    # Proxy PHP API & uploaded media
    ProxyPass        /api/     http://<PHP_BACKEND_INTERNAL_HOST>/skillsharex_backend/api/
    ProxyPassReverse /api/     http://<PHP_BACKEND_INTERNAL_HOST>/skillsharex_backend/api/
    ProxyPass        /uploads/ http://<PHP_BACKEND_INTERNAL_HOST>/skillsharex_backend/uploads/
    ProxyPassReverse /uploads/ http://<PHP_BACKEND_INTERNAL_HOST>/skillsharex_backend/uploads/

    # Pass Authorization header through to PHP
    RewriteEngine On
    RewriteCond %{HTTP:Authorization} ^(.*)
    RewriteRule .* - [E=HTTP_AUTHORIZATION:%1]

    <Directory /var/www/skillsharex-web/dist>
        AllowOverride None
        Require all granted
        FallbackResource /index.html
    </Directory>

    Header always set X-Content-Type-Options "nosniff"
    Header always set X-Frame-Options "DENY"
    Header always set Referrer-Policy "strict-origin-when-cross-origin"
    Header always set Strict-Transport-Security "max-age=31536000; includeSubDomains"
</VirtualHost>
```

---

## 4. Backend Production `.env` Checklist (Never Commit)

- `APP_BASE_URL=https://<YOUR_DOMAIN>`
- `DB_HOST`, `DB_USER` (non-root), `DB_PASS`, `DB_NAME`
- `CORS_ALLOWED_ORIGINS=https://<YOUR_DOMAIN>` *(safety net; explicit origin only, never `*`)*
- `AUTH_TOKEN_TTL_SECONDS=604800`
- `AUTH_IDLE_TTL_SECONDS=259200`
- `SMTP_*`, `GEMINI_API_KEY`
- PHP `gd` extension enabled (`extension=gd`)
- Apache `AllowOverride All` on `uploads/` so `uploads/.htaccess` blocks script execution

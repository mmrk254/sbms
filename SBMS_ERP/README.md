# SBMS ERP

Live demo: [sbms-erp.onrender.com](https://sbms-erp.onrender.com). The Spring Boot API is available at [sbms-api-oamj.onrender.com](https://sbms-api-oamj.onrender.com).

Web ERP for SBMS with a POS module, chatbot access, and backend proxying to the existing SBMS services.

## Run

```powershell
cd C:\Users\Mark\Desktop\Project\SBMS_ERP
node server.js
```

Open `http://localhost:3000` in Chrome.

## Configure

Copy `.env.example` to `.env` for local use. Set `SBMS_API_BASE_URL` to the backend base URL without a trailing slash. For a hosted demo, use the backend's HTTPS URL and keep the ERP and backend origins limited to the domains you control.

The ERP proxy stores the backend access token in an HttpOnly, same-site cookie and forwards it server-side. The browser keeps only display/session state in memory. Keep the ERP and its backend proxy on one origin so the session cookie is first-party.

## Hosted demo

The Node server listens on Render's `PORT` (default `3000`) and serves both the ERP pages and the same-origin `/api/*` proxy. In Render, create a free web service from the SBMS repository with root directory `SBMS_ERP/`, build command `npm install`, and start command `npm start`. Set `SBMS_API_BASE_URL` to `https://sbms-api-oamj.onrender.com` (without a trailing slash). The ERP proxy keeps access tokens in an HttpOnly, SameSite cookie; the browser never receives the backend bearer token.

Render's free service may sleep after inactivity. The first request after it sleeps can take longer while the ERP service wakes. The chatbot stays deferred until its provider is configured.

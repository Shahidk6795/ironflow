# IronFlow Frontend

React 19 + Vite 8 + Tailwind CSS 4 single-page app for gym front-desk staff and the platform super-admin.

See the [root README](../README.md) for the full-stack setup. This file covers the frontend only.

## Scripts

| Command           | What it does                                  |
| ----------------- | --------------------------------------------- |
| `npm run dev`     | Dev server with HMR on http://localhost:5173  |
| `npm run build`   | Production bundle into `dist/`                |
| `npm run preview` | Serve the production bundle locally           |
| `npm run lint`    | ESLint                                        |

## Configuration

Copy `.env.example` to `.env.local`. The only setting is `VITE_API_BASE_URL` (must end in `/api`).
It is inlined at **build time**, so changing it requires a rebuild.

## Structure

```
src/
├── api/client.js          axios instance; attaches the JWT from localStorage
├── components/            LoginView, MemberDrawer, RenewModal, PaymentsDrawer
├── utils/dates.js         local-calendar date helpers (never use toISOString() for dates)
├── constants.js           plan options and payment modes
└── App.jsx                shell, dashboard stats, members ledger, platform gyms view
```

## Deployment

- **Docker / Compose:** the `Dockerfile` builds the bundle and serves it with nginx, which also proxies
  `/api` to the API container, so the browser stays same-origin.
- **Vercel / static hosting:** set `VITE_API_BASE_URL` to the public API URL and add that site's origin
  to the API's `CORS_ALLOWED_ORIGINS`. `vercel.json` already contains the SPA rewrite and security headers.

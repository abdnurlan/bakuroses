This is a [Next.js](https://nextjs.org) project bootstrapped with [`create-next-app`](https://nextjs.org/docs/app/api-reference/cli/create-next-app).

## Getting Started

First, run the development server:

```bash
npm run dev
# or
yarn dev
# or
pnpm dev
# or
bun dev
```

Open [http://localhost:3000](http://localhost:3000) with your browser to see the result.

## Docker

The whole stack (Next.js frontend, Spring Boot backend, Postgres) runs with Compose:

```bash
cp env.docker.example .env   # adjust ports/secrets if needed
docker compose up -d --build
```

- Frontend → http://localhost:3000
- Backend → http://localhost:3002 (`/health`)
- Postgres → `localhost:5432` (change `POSTGRES_PORT` in `.env` if a local Postgres already owns it)

The backend applies its Flyway migrations (`backend/src/main/resources/db/migration`) on every
start. A database created by the earlier Prisma migrations is picked up as is: Flyway records it
as version 1 and only applies what came after. Seeding is manual because the seed **deletes all
products and order items** before recreating them:

```bash
docker compose exec backend java -jar bakuroses-api.jar seed
```

Uploads are bind-mounted from `backend/uploads`, so media added through the admin panel lands in
the repo directory. Database data lives in the `pgdata` named volume.

Notes:

- `NEXT_PUBLIC_*` and `BACKEND_URL` are baked into the frontend image at build time — change them
  in `.env` and re-run `docker compose up -d --build`.
- `nginx.conf` is for host-level TLS termination on the server and is not part of the Compose stack.

Common commands:

```bash
docker compose logs -f backend
docker compose down          # stop, keep data
docker compose down -v       # stop and DELETE the database
```

## Backend

Admin pages and checkout APIs use the separate Spring Boot backend (Java 21, `backend/`) on `http://localhost:3002`. If that server is down, frontend rewrites like `/api/zones/all` return `500`.

It reads the same environment variables as before (`backend/env.example`), from the environment
or from `backend/.env`. Run it in a second terminal (needs Java 21 and a local Postgres):

```bash
npm run backend:dev
```

Useful backend commands:

```bash
npm run backend:test      # unit tests
npm run backend:build     # backend/target/bakuroses-api.jar
npm run backend:db:seed   # DESTRUCTIVE: replaces products, see above
```

You can start editing the page by modifying `app/page.tsx`. The page auto-updates as you edit the file.

This project uses [`next/font`](https://nextjs.org/docs/app/building-your-application/optimizing/fonts) to automatically optimize and load [Geist](https://vercel.com/font), a new font family for Vercel.

## Learn More

To learn more about Next.js, take a look at the following resources:

- [Next.js Documentation](https://nextjs.org/docs) - learn about Next.js features and API.
- [Learn Next.js](https://nextjs.org/learn) - an interactive Next.js tutorial.

You can check out [the Next.js GitHub repository](https://github.com/vercel/next.js) - your feedback and contributions are welcome!

## Deploy on Vercel

The easiest way to deploy your Next.js app is to use the [Vercel Platform](https://vercel.com/new?utm_medium=default-template&filter=next.js&utm_source=create-next-app&utm_campaign=create-next-app-readme) from the creators of Next.js.

Check out our [Next.js deployment documentation](https://nextjs.org/docs/app/building-your-application/deploying) for more details.

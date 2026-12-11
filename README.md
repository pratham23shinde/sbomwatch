# SBOMwatch

Dependency exposure tracker. Upload the lockfile, pom.xml, requirements file or CycloneDX SBOM for each
service. SBOMwatch matches every package version against an advisory catalogue, lists the services that
ship a vulnerable version, and re-checks them when an advisory changes.

## Layout

| Path | What it is |
| --- | --- |
| `common/` | Shared security: API keys, rate limiting, security headers, problem responses |
| `advisory-service/` | Advisory catalogue, version ordering, match endpoint (port 8182) |
| `inventory-service/` | Services, SBOM parsing, exposures, decisions, live feed (port 8181) |
| `web/` | Angular console and landing page (dev server port 4500) |
| `deploy/nginx.conf` | Gateway: one origin, internal routes blocked, rate limits, headers |
| `scripts/new-keys.ps1` | Prints fresh local keys. Nothing is written to disk. |

## Run it locally

Generate keys (they change each time), then start each service in its own terminal:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/new-keys.ps1
```

Paste the three `$env:` lines into each terminal. For the console, also set the writer key for the dev proxy:

```powershell
$env:SBOMWATCH_WRITER_KEY = "<the writer key from new-keys.ps1>"
```

Then start the services:

```powershell
.\mvnw.cmd -pl advisory-service spring-boot:run
.\mvnw.cmd -pl inventory-service spring-boot:run
cd web; npx ng serve --port 4500
```

Open http://localhost:4500. There is no sign-in yet: the console opens straight to the overview. The dev proxy (`web/proxy.conf.js`) attaches the writer key on the server side, so the browser never holds a key.

**Local only.** Anyone who can reach the dev server has the writer role. Do not run the dev server on a shared network, and do not use `proxy.conf.js` in production. Sign-in comes back before any shared use.

The services refuse to start without their keys. There is no default key.

## Tests

```powershell
.\mvnw.cmd -pl common,advisory-service,inventory-service -am test
cd web; npx ng test --watch=false
```

## Security model

- Three keys: viewer (reads), writer (also writes), internal (service to service only). Keys are compared as
  SHA-256 digests in constant time. A key must be at least 32 characters.
- The console holds no key. The dev proxy adds the writer key on the server side. Keys never go in URLs or in the page.
- The React Bits components are bundled into `web/public/react/`. Rebuild them with `npm run build:react` (it runs before start, build and test).
- Uploads: 2 MB limit, format detected from content, XML with DOCTYPE refused (no entity expansion or external
  entities), JSON depth and size limited, file names stripped of paths.
- Every error has the same shape and carries no stack trace.
- The internal endpoints are routed nowhere by the gateway. `/internal/*` returns 404 at the edge.
- Rate limiting per client address. Client addresses come from X-Forwarded-For only from the trusted proxy.

## Known limits

- The bundled advisory data is a sample of nine well-known advisories. Ranges and severities are simplified.
  Refresh from NVD or the GitHub Advisory Database before relying on it.
- A pom.xml lists direct dependencies only. Use a CycloneDX SBOM for the full tree.
- There is no sign-in yet. The name recorded on a decision is typed, not verified, and everyone at the console has the writer role.
- Storage is an embedded H2 file under `inventory-service/data/`, with no network listener.
- The gateway (`deploy/nginx.conf`) has not been run in this build. Validate it before deploying.

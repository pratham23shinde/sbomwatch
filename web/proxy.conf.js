/**
 * Local development proxy. It forwards /api to the two services and attaches the writer key
 * from the environment, so the browser never holds a key.
 *
 *   SBOMWATCH_WRITER_KEY   the key the console sends (required for uploads and decisions)
 *
 * This is for one developer's machine only. Anyone who can reach this dev server gets the
 * writer role. Real access control comes back with sign-in, and the production gateway
 * (deploy/nginx.conf) must not use this file.
 */
const writerKey = process.env.SBOMWATCH_WRITER_KEY;

if (!writerKey) {
  console.warn('[proxy] SBOMWATCH_WRITER_KEY is not set: API calls will be rejected by the services.');
}

const headers = writerKey ? { 'X-Api-Key': writerKey } : {};

module.exports = {
  '/api/advisories': { target: 'http://localhost:8182', secure: false, headers },
  '/api': { target: 'http://localhost:8181', secure: false, headers },
};

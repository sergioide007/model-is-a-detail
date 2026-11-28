// Local development issuer, for demos and CI without Keycloak. It writes an RSA key pair to a
// git-ignored directory and mints RS256 access tokens shaped like Keycloak's (issuer, audience,
// preferred_username, realm_access.roles). The API only trusts it when started with its public key.
//   node demo/tokens.js init <dir>
//   node demo/tokens.js mint <dir> <user> <role[,role]> [ttl-seconds] [--expired | --tampered]
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');

const ISSUER = 'urn:model-is-a-detail:dev-issuer';
const AUDIENCE = 'screened-transfers-api';
const [command, dir, user, roles = 'customer', ttl = '900', variant] = process.argv.slice(2);
const encode = (value) => Buffer.from(JSON.stringify(value)).toString('base64url');

function init() {
  fs.mkdirSync(dir, { recursive: true });
  if (fs.existsSync(path.join(dir, 'private.pem'))) return;
  const { publicKey, privateKey } = crypto.generateKeyPairSync('rsa', { modulusLength: 2048 });
  fs.writeFileSync(path.join(dir, 'public.pem'), publicKey.export({ type: 'spki', format: 'pem' }));
  fs.writeFileSync(path.join(dir, 'private.pem'), privateKey.export({ type: 'pkcs8', format: 'pem' }), { mode: 0o600 });
}

function claimsFor(roleList) {
  const now = Math.floor(Date.now() / 1000);
  const exp = variant === '--expired' ? now - 300 : now + Number(ttl);
  return {
    iss: ISSUER, aud: AUDIENCE, sub: crypto.randomUUID(), preferred_username: user,
    realm_access: { roles: roleList }, iat: now, exp, jti: crypto.randomUUID(),
  };
}

function mint() {
  const signingInput = `${encode({ alg: 'RS256', typ: 'JWT', kid: 'dev' })}.${encode(claimsFor(roles.split(',')))}`;
  const key = fs.readFileSync(path.join(dir, 'private.pem'));
  const signature = crypto.sign('RSA-SHA256', Buffer.from(signingInput), key).toString('base64url');
  if (variant !== '--tampered') return `${signingInput}.${signature}`;
  const forgedPayload = encode(claimsFor(['compliance_analyst', 'operations']));
  return `${signingInput.split('.')[0]}.${forgedPayload}.${signature}`;
}

if (command === 'init') init();
else if (command === 'mint') process.stdout.write(mint());
else { console.error('usage: tokens.js init <dir> | mint <dir> <user> <roles> [ttl] [--expired|--tampered]'); process.exitCode = 1; }

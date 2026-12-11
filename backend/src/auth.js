import crypto from 'node:crypto';
import { promisify } from 'node:util';

const scryptAsync = promisify(crypto.scrypt);

const SESSION_TTL_SECONDS = 30 * 24 * 60 * 60;
const PLACEHOLDER_GOOGLE_CLIENT_ID = 'YOUR_GOOGLE_WEB_CLIENT_ID';

export function createSessionSigner(configuredSecret) {
  const secretKey =
    typeof configuredSecret === 'string' && configuredSecret.trim().length > 0
      ? Buffer.from(configuredSecret.trim(), 'utf8')
      : crypto.randomBytes(32);

  function signToken({ accountKey, accountId, provider }) {
    const nowSec = Math.floor(Date.now() / 1000);
    const payload = {
      sub: accountKey,
      aid: accountId,
      prv: provider || 'password',
      iat: nowSec,
      exp: nowSec + SESSION_TTL_SECONDS
    };
    const encoded = Buffer.from(JSON.stringify(payload), 'utf8').toString('base64url');
    const sig = crypto.createHmac('sha256', secretKey).update(encoded).digest('base64url');
    return `${encoded}.${sig}`;
  }

  function verifyToken(token) {
    if (typeof token !== 'string') return null;
    const parts = token.trim().split('.');
    if (parts.length !== 2) return null;
    const [encoded, providedSig] = parts;
    if (!encoded || !providedSig) return null;

    const expectedSig = crypto.createHmac('sha256', secretKey).update(encoded).digest('base64url');
    const providedBuf = Buffer.from(providedSig, 'utf8');
    const expectedBuf = Buffer.from(expectedSig, 'utf8');
    if (providedBuf.length !== expectedBuf.length || !crypto.timingSafeEqual(providedBuf, expectedBuf)) {
      return null;
    }

    try {
      const payload = JSON.parse(Buffer.from(encoded, 'base64url').toString('utf8'));
      if (!payload || typeof payload.sub !== 'string' || typeof payload.exp !== 'number') {
        return null;
      }
      if (Math.floor(Date.now() / 1000) >= payload.exp) {
        return null;
      }
      return payload;
    } catch {
      return null;
    }
  }

  return { signToken, verifyToken };
}

export async function hashPassword(password) {
  const salt = crypto.randomBytes(16).toString('hex');
  const derived = await scryptAsync(password, salt, 64);
  return `scrypt$${salt}$${Buffer.from(derived).toString('hex')}`;
}

export async function verifyPassword(password, storedHash) {
  if (typeof password !== 'string' || typeof storedHash !== 'string') return false;
  const parts = storedHash.split('$');
  if (parts.length !== 3 || parts[0] !== 'scrypt') return false;
  const [, salt, expectedHex] = parts;
  if (!salt || !expectedHex) return false;
  const derived = await scryptAsync(password, salt, 64);
  const actualBuf = Buffer.from(derived);
  const expectedBuf = Buffer.from(expectedHex, 'hex');
  if (actualBuf.length !== expectedBuf.length) return false;
  return crypto.timingSafeEqual(actualBuf, expectedBuf);
}

/**
 * Verifies a Google ID Token directly with Google's official tokeninfo endpoint (no Firebase).
 */
export async function verifyGoogleIdTokenWithGoogle(idToken, expectedClientId = '') {
  if (typeof idToken !== 'string' || idToken.trim().length < 20 || idToken.length > 8192) {
    throw Object.assign(new Error('Invalid Google ID token format.'), {
      status: 400,
      code: 'INVALID_GOOGLE_TOKEN'
    });
  }

  const endpoint = new URL('https://oauth2.googleapis.com/tokeninfo');
  endpoint.searchParams.set('id_token', idToken.trim());

  const response = await fetch(endpoint.toString(), {
    method: 'GET',
    headers: { Accept: 'application/json' }
  });

  if (!response.ok) {
    throw Object.assign(new Error('Google ID token verification failed.'), {
      status: 401,
      code: 'GOOGLE_TOKEN_REJECTED'
    });
  }

  const claims = await response.json();
  const iss = typeof claims.iss === 'string' ? claims.iss.trim() : '';
  if (iss && iss !== 'https://accounts.google.com' && iss !== 'accounts.google.com') {
    throw Object.assign(new Error('Untrusted Google token issuer.'), {
      status: 401,
      code: 'GOOGLE_ISSUER_INVALID'
    });
  }

  const cleanExpectedClientId = typeof expectedClientId === 'string' ? expectedClientId.trim() : '';
  if (
    cleanExpectedClientId &&
    cleanExpectedClientId !== PLACEHOLDER_GOOGLE_CLIENT_ID &&
    claims.aud !== cleanExpectedClientId
  ) {
    throw Object.assign(new Error('Google token audience mismatch.'), {
      status: 401,
      code: 'GOOGLE_AUDIENCE_MISMATCH'
    });
  }

  const emailVerified = claims.email_verified === true || claims.email_verified === 'true';
  const email = typeof claims.email === 'string' ? claims.email.trim().toLowerCase() : '';
  const sub = typeof claims.sub === 'string' ? claims.sub.trim() : '';
  if (!emailVerified || !email || !sub) {
    throw Object.assign(new Error('Verified Google email and subject are required.'), {
      status: 401,
      code: 'GOOGLE_EMAIL_UNVERIFIED'
    });
  }

  return {
    sub,
    email,
    displayName: typeof claims.name === 'string' ? claims.name.trim().slice(0, 64) : null,
    photoUrl: typeof claims.picture === 'string' ? claims.picture.trim().slice(0, 512) : null
  };
}

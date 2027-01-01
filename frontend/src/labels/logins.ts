export const PROVIDER_NAMES: Record<string, string> = { google: 'Google', discord: 'Discord' };

// what went wrong in a provider's login, which comes back to /login?error=...
export function loginError(error: string | null): string | null {
  if (error === null) {
    return null;
  }
  if (error === 'unverified-email') {
    return "That account's email address isn't verified: verify it with its provider, or log in with your email below.";
  }
  return "The login didn't work: try again.";
}

// what went wrong in linking one, which comes back to /settings?error=...
export function linkError(error: string | null): string | null {
  if (error === null) {
    return null;
  }
  if (error === 'taken') {
    return "That account logs in another user here, one with games, so it can't be linked to you.";
  }
  return "The account wasn't linked: try again.";
}

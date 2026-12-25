const encoder = new TextEncoder();

export function toBase64Url(bytes: Uint8Array): string {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

export function generateSecret(byteLength = 32): string {
  const bytes = new Uint8Array(byteLength);
  crypto.getRandomValues(bytes);
  return toBase64Url(bytes);
}

export async function sha256Base64Url(value: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", encoder.encode(value));
  return toBase64Url(new Uint8Array(digest));
}

export function constantTimeEqual(a: string, b: string): boolean {
  const aBytes = encoder.encode(a);
  const bBytes = encoder.encode(b);
  const maxLen = Math.max(aBytes.length, bBytes.length);
  let diff = aBytes.length ^ bBytes.length;
  for (let i = 0; i < maxLen; i++) {
    diff |= (aBytes[i] ?? 0) ^ (bBytes[i] ?? 0);
  }
  return diff === 0;
}

export async function verifySecretHash(
  presentedSecret: string,
  expectedHash: string
): Promise<boolean> {
  if (!presentedSecret || !expectedHash) return false;
  const actualHash = await sha256Base64Url(presentedSecret);
  return constantTimeEqual(actualHash, expectedHash);
}

export async function verifyBearerSecret(
  authHeader: string | null,
  expectedSecret: string | undefined
): Promise<boolean> {
  if (!authHeader || !expectedSecret || expectedSecret.trim().length < 24) {
    return false;
  }
  const match = /^Bearer\s+(.+)$/.exec(authHeader.trim());
  if (!match) return false;
  const presented = match[1].trim();
  const [aHash, bHash] = await Promise.all([
    sha256Base64Url(presented),
    sha256Base64Url(expectedSecret.trim()),
  ]);
  return constantTimeEqual(aHash, bHash);
}

export function isUuid(value: string): boolean {
  return /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(
    value.trim()
  );
}

// Deterministic public SPAKE2 vectors. Does not replace existing auth/QR vectors.
import { createHash, createHmac, createCipheriv, pbkdf2Sync } from "node:crypto";
import { readFileSync, writeFileSync } from "node:fs";
import assert from "node:assert/strict";
const path = new URL("../protocol/pairing-v1.json", import.meta.url);
const spec = JSON.parse(readFileSync(path, "utf8"));
const p = BigInt("0xffffffff00000001000000000000000000000000ffffffffffffffffffffffff");
const order = BigInt("0xffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551");
const b = BigInt("0x5ac635d8aa3a93e7b3ebbd55769886bc651d06b0cc53b0f63bce3c3e27d2604b");
const mod = x => (x % p + p) % p;
function pow(a, n) { let r = 1n; for(a = mod(a); n; n >>= 1n, a = mod(a*a)) if(n & 1n) r = mod(r*a); return r; }
function add(a, c) {
  if(!a) return c; if(!c) return a;
  if(a[0] === c[0] && mod(a[1]+c[1]) === 0n) return null;
  const s = a[0] === c[0] ? mod((3n*a[0]*a[0]-3n)*pow(2n*a[1], p-2n)) : mod((c[1]-a[1])*pow(c[0]-a[0], p-2n));
  const x = mod(s*s-a[0]-c[0]); return [x, mod(s*(a[0]-x)-a[1])];
}
function mul(a, n) { let r = null; for(; n; n >>= 1n, a = add(a, a)) if(n & 1n) r = add(r, a); return r; }
const neg = a => [a[0], mod(-a[1])];
const G = [BigInt("0x6b17d1f2e12c4247f8bce6e563a440f277037d812deb33a0f4a13945d898c296"), BigInt("0x4fe342e2fe1a7f9b8ee7eb4a7c0f9e162bce33576b315ececbb6406837bf51f5")];
function compressed(s) { const x = BigInt("0x" + s.slice(2)); let y = pow(mod(x*x*x-3n*x+b), (p+1n)/4n); if(Number(y & 1n) !== Number.parseInt(s.slice(0, 2), 16)%2) y = mod(-y); return [x, y]; }
const M = compressed("02886e2f97ace46e55ba9dd7242579f2993b64e16ef3dcab95afd497333d8fa12f");
const N = compressed("03d8bbd6c639c62937b04d997f38c3770719c629d7014d49a24b4f98baa1292b49");
const scalar = n => Buffer.from(n.toString(16).padStart(64, "0"), "hex");
const point = a => Buffer.concat([Buffer.from([4]), scalar(a[0]), scalar(a[1])]);
const hmac = (key, bytes) => createHmac("sha256", key).update(bytes).digest();
function keys(a, c, pa, pb, z, w) {
  const tt = Buffer.concat([Buffer.from(a), Buffer.from(c), point(pa), point(pb), point(z), scalar(w)].flatMap(v => {
    const len = Buffer.alloc(8); len.writeBigUInt64LE(BigInt(v.length)); return [len, v];
  }));
  const hash = createHash("sha256").update(tt).digest();
  const k = hmac(hmac(Buffer.alloc(32), hash.subarray(16)), Buffer.from("ConfirmationKeys\x01"));
  return { encryption: hash.subarray(0, 16), ca: hmac(k.subarray(0, 16), tt), cb: hmac(k.subarray(16), tt) };
}
const xHex = "43dd0fd7215bdcb482879fca3220c6a968e66d70b1356cac18bb26c84a78d729";
const yHex = "dcb60106f276b02606d8ef0a328c02e4b629f84f89786af5befb0bc75b6e66be";
const x = BigInt("0x"+xHex), y = BigInt("0x"+yHex);
const rfcW = "2ee57912099d31560b3a44b1184b9b4866e904c49d12ac5042c97dca461b1a5f";
function exchange(w, a, c) {
  const pa = add(mul(G, x), mul(M, w)), pb = add(mul(G, y), mul(N, w));
  const z = mul(add(pa, neg(mul(M, w))), y);
  assert.deepEqual(z, mul(add(pb, neg(mul(N, w))), x));
  return { pa, pb, ...keys(a, c, pa, pb, z, w) };
}
const rfc = exchange(BigInt("0x"+rfcW), "server", "client");
assert.equal(rfc.encryption.toString("hex"), "0e0672dc86f8e45565d338b0540abe69");
assert.equal(rfc.ca.toString("hex"), "58ad4aa88e0b60d5061eb6b5dd93e80d9c4f00d127c65b3b35b1b5281fee38f0");
spec.spake2_rfc_vector = { source: "https://www.rfc-editor.org/rfc/rfc9382.html#appendix-B", w: rfcW, x: xHex, y: yHex, ke: rfc.encryption.toString("hex"), ca: rfc.ca.toString("hex"), cb: rfc.cb.toString("hex") };
const key = "01234", nonce = Buffer.alloc(32, 3).toString("base64");
const w = BigInt("0x" + pbkdf2Sync(key, "LinkOS/key/spake2/v1", 10000, 40, "sha256").toString("hex")) % order;
const e = exchange(w, "LinkOS/key/phone/v1\n"+nonce, "LinkOS/key/computer/v1");
const start = JSON.stringify({ v: 1, type: "key_start", nonce, element: point(e.pa).toString("base64") });
const challenge = JSON.stringify({ v: 1, type: "key_challenge", nonce, element: point(e.pb).toString("base64"), proof: e.cb.toString("base64") });
const finish = JSON.stringify({ v: 1, type: "key_finish", nonce, proof: e.ca.toString("base64") });
const qr = { v: 1, name: "Key PC", server_id: "ab".repeat(32), endpoint: "wss://192.168.1.2:53317/linkos", alternate_endpoint: "bt://02:12:34:56:78:9A/linkos", token: Buffer.alloc(32, 9).toString("base64"), expires: 220 };
const iv = Buffer.alloc(12, 7), cipher = createCipheriv("aes-128-gcm", e.encryption, iv);
cipher.setAAD(Buffer.from("LinkOS/key/offer/v1\n"+nonce+"\n"));
const sealed = Buffer.concat([cipher.update(JSON.stringify(qr)), cipher.final(), cipher.getAuthTag()]).toString("base64");
spec.key_pairing = {
  version: 1, password: "five uniformly random ASCII digits 00000-99999, leading zeros preserved; trim outer ASCII spaces only",
  lifetime: "same 120 second single-use QR ticket, wall clock and monotonic TTL, no persistence",
  attempt_limit: "five new valid SPAKE2 starts per ticket across Wi-Fi and Bluetooth; retries with same nonce/message/source reuse exchange, never reset quota; QR remains usable when code lookup quota is exhausted",
  wifi: "UDP 53318 IPv4 selected interface subnet, max 10 messages/second. Broadcast only key_probe; key_available reveals no identity/token. SPAKE2 is unicast, fresh x per candidate. Loopback tests use dynamic ports",
  bluetooth: "existing RFCOMM UUID, system paired devices. Two strict bounded JSON lines before TLS; normal TLS ClientHello preserved. Bluetooth and UDP share ticket/quota",
  bounds: "strict fields/types/canonical Base64; no unknown or duplicate fields. 1024 bytes per message (including LF on RFCOMM). Max five pending exchanges, ten second deadline bound to sender; twenty second total phone lookup",
  suite: "RFC9382 SPAKE2-P256-SHA256-HKDF-HMAC, RFC M/N, uncompressed SEC1 points, on-curve and non-identity validation, cofactor=1; fresh nonzero x/y",
  w: "PBKDF2-HMAC-SHA256(password, UTF8(LinkOS/key/spake2/v1), iterations=10000, length=40 bytes), big-endian integer mod P256 order",
  identities: "A=UTF8(LinkOS/key/phone/v1\\n{client nonce}), B=UTF8(LinkOS/key/computer/v1)",
  transcript: "RFC9382 TT=LE64(len(A))||A||LE64(len(B))||B||LE64(len(pA))||pA||LE64(len(pB))||pB||LE64(len(K))||K||LE64(32)||w(big endian 32 bytes)",
  key_schedule: "Ke||Ka=SHA256(TT); HKDF-SHA256(Ka,nil,ConfirmationKeys,32) split KcA/KcB; confirmation HMAC-SHA256(KcA/B,TT)",
  messages: [
    "key_probe / key_available: v=1,type,nonce=32 random bytes Base64",
    "key_start: v=1,type,nonce,element=pA Base64",
    "key_challenge: v=1,type,nonce,element=pB Base64,proof=cB Base64",
    "key_finish: v=1,type,nonce,proof=cA Base64; rejected before QR disclosure on mismatch",
    "key_offer: v=1,type,nonce,iv=12 random bytes Base64,sealed=AES-128-GCM(Ke, original QR JSON)||16 byte tag; AAD=UTF8(LinkOS/key/offer/v1\\n{nonce}\\n)"
  ],
  trust: "only after both confirmations and encrypted offer, run original SPKI-pinned TLS1.3/AES256 plus phone signature. Discovery never writes trust or consumes auth token; no TLS fallback",
  invalidate: ["regenerate", "pair auth consumption", "revoke", "stop", "listener topology change", "expiry"]
};
spec.key_vector = { key, nonce, x: xHex, y: yHex, start, challenge, finish, qr, offer: JSON.stringify({ v: 1, type: "key_offer", nonce, iv: iv.toString("base64"), sealed }) };
writeFileSync(path, JSON.stringify(spec, null, 2) + "\n");
console.log("Updated five-digit SPAKE2 vectors; RFC check and existing auth/QR vectors preserved.");

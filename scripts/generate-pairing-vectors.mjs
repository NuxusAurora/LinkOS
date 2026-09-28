// Public test fixtures only. The temporary signing key is never saved.
import { generateKeyPairSync, sign, createHash } from 'node:crypto';
import { writeFileSync } from 'node:fs';
const { privateKey, publicKey } = generateKeyPairSync('ec', { namedCurve: 'prime256v1' });
const key = publicKey.export({ type: 'spki', format: 'der' });
const server_id = createHash('sha256').update('LinkOS fixture server').digest('hex');
const challenge = Buffer.alloc(32, 7).toString('base64');
const auth = { v: 1, mode: 'pair', public_key: key.toString('base64'), name: '测试手机', token: Buffer.alloc(32, 9).toString('base64'), signature: '' };
const transcript = a => Buffer.from(`LinkOS/auth/v1\n${server_id}\n${challenge}\n${a.mode}\n${a.public_key}\n${Buffer.from(a.name).toString('base64')}\n${a.token}\n`);
auth.signature = sign('sha256', transcript(auth), privateKey).toString('base64');
const resume = { ...auth, mode: 'resume', token: '' };
resume.signature = sign('sha256', transcript(resume), privateKey).toString('base64');
const base = { server_id, challenge };
const fixture = {
  version: 1,
  transport: { path: '/linkos', tls: '1.3', cipher: 'TLS_AES_256_GCM_SHA384', max_message_bytes: 4096, auth_timeout_seconds: 15, max_connections: 16 },
  qr: { fields: ['v','name','server_id','endpoint','token','expires'], lifetime_seconds: 120, token: '32 random bytes, standard padded Base64', server_id: 'lowercase SHA-256 hex of DER SubjectPublicKeyInfo', expires: 'Unix seconds; exclusive upper bound', endpoint: 'wss://IPv4:port/linkos; no redirect, hostname, query, userinfo' },
  identity: { algorithm: 'P-256', public_key: 'DER SubjectPublicKeyInfo, standard padded Base64', signature: 'SHA256withECDSA, ASN.1 DER, standard padded Base64', server_proof: 'TLS 1.3 CertificateVerify against QR/stored SPKI fingerprint; certificate validity, self-signature and IP SAN verified' },
  transcript: 'UTF-8: LinkOS/auth/v1\\n{server_id}\\n{challenge}\\n{mode}\\n{public_key}\\n{base64_utf8_name}\\n{token}\\n',
  messages: {
    challenge: { v:1, type:'challenge', server_id:'hex', challenge:'32 random bytes, Base64' },
    auth: 'v, mode (pair/resume), public_key, name (1-64 UTF-8 bytes), token (empty for resume), signature; unknown/duplicate fields rejected',
    ready: { v:1, type:'ready', server_id:'hex', session_id:'32 random bytes, Base64' },
    revoke: '{"type":"revoke"}', revoked: '{"type":"revoked"}',
    heartbeat: 'WebSocket ping every 15s; idle timeout 45s; no business messages'
  },
  auth_vectors: [
    { name:'valid_pair', ...base, auth, valid:true },
    { name:'valid_resume', ...base, auth:resume, valid:true },
    { name:'old_challenge_replay', ...base, challenge:Buffer.alloc(32,8).toString('base64'), auth, valid:false },
    { name:'changed_server_identity', ...base, server_id:'a'.repeat(64), auth, valid:false },
    { name:'tampered_name', ...base, auth:{...auth,name:'另一台手机'}, valid:false },
    { name:'tampered_mode', ...base, auth:{...auth,mode:'resume',token:''}, valid:false },
    { name:'tampered_token', ...base, auth:{...auth,token:Buffer.alloc(32,10).toString('base64')}, valid:false },
    { name:'unknown_version', ...base, auth:{...auth,v:2}, valid:false }
  ],
  transcript_vector: { ...base, auth, utf8_base64: transcript(auth).toString('base64') }
};
writeFileSync(new URL('../protocol/pairing-v1.json', import.meta.url), JSON.stringify(fixture,null,2)+'\n');

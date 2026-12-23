/**
*  * GRCS Worker v3.4.0
* Cloudflare Worker — خادم الدخول الآمن + FCM HTTP v1 (Android/WebToApp) + Web Push RFC 8291 (iOS Safari/PWA)
* منشور على: https://grcs-push.dev-mr07.workers.dev
*
* Endpoints:
*   POST /auth/salt         — ملح كلمة المرور لاسم مستخدم (لحساب البصمة على الجهاز)
*   POST /auth/login        — يتحقق من البصمة ويُصدر Firebase custom token يحمل (الدور/المخيم/الأسرة)
*   POST /auth/activate     — تفعيل حساب بلا كلمة مرور (أول دخول)
*   POST /register          — WebToApp يرسل FCM token (لا يحتاج مفتاح)
*   POST /register-webpush  — متصفح PWA يرسل PushSubscription (لا يحتاج مفتاح)
*   POST /push              — الأدمن يرسل إشعار للجميع (رمز دخول أدمن؛ المفتاح القديم فقط قبل ترقية الأمان)
*   POST /push/register     — جهاز مسجَّل الدخول يحفظ رمز FCM أو اشتراك Web Push (الهوية من رمز الدخول لا من الطلب)
*   POST /push/unregister   — حذف رمز الجهاز عند تسجيل الخروج (الهاتف المشترك لا يستلم رسائل الحساب السابق)
*   POST /push/notify       — بعد كتابة رسالة: يصل إشعارها فوراً لأصحابها فقط
*   GET  /                  — فحص حالة الـWorker
*   POST /backup/upload     — رفع نسخة احتياطية يومية مضغوطة (رمز دخول: الأدمن لكل المخيمات، المندوب لمخيمه) → R2
*   GET  /backup/list       — قائمة النسخ المتاحة حسب صلاحية صاحب الرمز
*   GET  /backup/get?key=   — تنزيل نسخة
*   Cron (scheduled)        — حذف النسخ الأقدم من 30 يوماً
*
* v3.4.0: إشعار فوري لكل رسالة لمستلميها فقط. المستلمون يُحسبون على الخادم من مسار الرسالة ومن رمز المرسل،
*   والرسالة تُقرأ من Firestore نفسه فلا يمكن انتحالها. الجماهير الكبيرة (بث المستفيدين) عبر مواضيع FCM بنص عام
*   حتى لا يقرأ مشترك دخيل نص الرسالة. حُذف مفتاح الإرسال القديم (secV=2 أوقفه أصلاً).
* v3.3.0: نسخ احتياطي يومي إلى R2 (ربط باسم BACKUPS + Cron يومي). الـWorker لا يحلل البيانات — يخزّنها كما هي
*   فيبقى ضمن حدود الخطة المجانية (وقت معالجة ضئيل، طلب فرعي واحد لكل عملية).
* v3.2.0: خادم دخول — التطبيق لم يعد يقرأ الحسابات قبل الدخول؛ قواعد Firestore تعتمد رمز الدخول.
*   لا Secrets جديدة: نفس FIREBASE_SA يوقّع رموز الدخول. يلزم تفعيل Authentication في Firebase Console مرة واحدة.
* v2.8.3: إضافة قناة Web Push كاملة (تشفير aes128gcm + توقيع VAPID ES256)
*   للعمل على iOS 16.4+ عبر PWA مستضافة — بجانب قناة FCM النيتيف الموجودة
*   دون أي تغيير عليها. يحتاج Secret جديد: VAPID_PRIVATE_JWK
* v2.8.2: استبدال API key بـService Account (cloud-platform scope) لكل Firestore
*/

const FIREBASE_PROJECT = 'gaza-camps-grcs';
const WORKER_VERSION   = '3.4.0';
const BACKUP_KEEP_DAYS = 30;
const BACKUP_MAX_BYTES = 25 * 1024 * 1024;
const CUSTOM_TOKEN_AUD = 'https://identitytoolkit.googleapis.com/google.identity.identitytoolkit.v1.IdentityToolkit';

// المفتاح العام لـVAPID — نفس القيمة المضبوطة بالتطبيق (index.html، VAPID_PUBLIC_KEY)
const VAPID_PUBLIC_KEY = 'BDw946aiYJUR-3MqBgRq1vmaw8qAToZeiTwiV_96JD1pUFxQ_ZCRgHIo_3XQvyP881TO0mn-yNptoeOwP8xKGDA';
const VAPID_SUBJECT    = 'mailto:admin@wasla-system.local';

const CORS_HEADERS = {
'Access-Control-Allow-Origin':  '*',
'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
'Access-Control-Allow-Headers': 'Content-Type, Authorization',
};

const FS_BASE = `https://firestore.googleapis.com/v1/projects/${FIREBASE_PROJECT}/databases/(default)/documents`;

/* ── Router ─────────────────────────────────────────────────────── */
export default {
async fetch(request, env) {
const url    = new URL(request.url);
const path   = url.pathname.replace(/\/+$/, '') || '/';
const method = request.method;

if (method === 'OPTIONS') {
return new Response(null, { status: 204, headers: CORS_HEADERS });
}
if (path.startsWith('/backup/')) {
try {
if (path === '/backup/upload' && method === 'POST') return await handleBackupUpload(request, env, url);
if (path === '/backup/list' && method === 'GET')    return await handleBackupList(request, env);
if (path === '/backup/get' && method === 'GET')     return await handleBackupGet(request, env, url);
} catch (e) {
console.error('backup error:', e.message);
return json({ error: 'server', detail: String(e.message || e).slice(0, 200) }, 500);
}
return json({ error: 'Not Found' }, 404);
}
if (method === 'GET') {
return json({ status: 'ok', version: WORKER_VERSION, project: FIREBASE_PROJECT, auth: true, backups: !!env.BACKUPS });
}
if (method === 'POST' && path.startsWith('/auth/')) {
try {
if (path === '/auth/salt')     return await handleSalt(request, env);
if (path === '/auth/login')    return await handleLogin(request, env);
if (path === '/auth/activate') return await handleActivate(request, env);
} catch (e) {
console.error('auth error:', e.message);
return json({ error: 'server', detail: String(e.message || e).slice(0, 200) }, 500);
}
}
if (method === 'POST' && path.startsWith('/push/')) {
try {
if (path === '/push/register')   return await handlePushRegister(request, env);
if (path === '/push/unregister') return await handlePushUnregister(request, env);
if (path === '/push/notify')     return await handlePushNotify(request, env);
} catch (e) {
console.error('push error:', e.message);
return json({ error: 'server', detail: String(e.message || e).slice(0, 200) }, 500);
}
return json({ error: 'Not Found' }, 404);
}
if (path === '/register' && method === 'POST') {
return handleRegister(request, env);
}
if (path === '/register-webpush' && method === 'POST') {
return handleRegisterWebPush(request, env);
}
if (method === 'POST' && (path === '/push' || path === '/')) {
if (!(await isPushAuthorized(request, env))) {
return json({ error: 'Unauthorized' }, 401);
}
return handlePush(request, env);
}
return json({ error: 'Not Found' }, 404);
},
async scheduled(event, env, ctx) {
ctx.waitUntil(pruneBackups(env));
}
};

/* ══════════════ النسخ الاحتياطي اليومي (R2) ══════════════ */
function gazaDay(ms) { return new Date((ms ?? Date.now()) + 3 * 3600 * 1000).toISOString().slice(0, 10); }
async function backupClaims(request) {
const auth = request.headers.get('Authorization') || '';
if (!auth.startsWith('Bearer ')) return null;
const c = await verifyIdToken(auth.slice(7));
return c && ['admin', 'delegate', 'dataentry'].includes(c.role) ? c : null;
}
function backupAllowed(c, key) {
if (c.role === 'admin') return true;
return !!c.camp && key.endsWith('/camp-' + c.camp + '.json.gz');
}
async function handleBackupUpload(request, env, url) {
if (!env.BACKUPS) return json({ error: 'r2_not_configured' }, 501);
const c = await backupClaims(request);
if (!c) return json({ error: 'Unauthorized' }, 401);
const scope = url.searchParams.get('scope') === 'all' ? 'all' : 'camp';
const camp = c.role === 'admin' ? (url.searchParams.get('camp') || '') : String(c.camp || '');
if (scope === 'all' && c.role !== 'admin') return json({ error: 'Forbidden' }, 403);
if (scope === 'camp' && !/^[\w-]{1,128}$/.test(camp)) return json({ error: 'Forbidden' }, 403);
const body = await request.arrayBuffer();
if (!body.byteLength || body.byteLength > BACKUP_MAX_BYTES) return json({ error: 'bad_size' }, 413);
const key = `backups/${gazaDay()}/${scope === 'all' ? 'all' : 'camp-' + camp}.json.gz`;
await env.BACKUPS.put(key, body, {
httpMetadata: { contentType: 'application/gzip' },
customMetadata: { by: String(c.user_id || c.sub || ''), role: c.role, camp, persons: String(url.searchParams.get('n') || '') }
});
return json({ ok: true, key, size: body.byteLength });
}
async function handleBackupList(request, env) {
if (!env.BACKUPS) return json({ error: 'r2_not_configured' }, 501);
const c = await backupClaims(request);
if (!c) return json({ error: 'Unauthorized' }, 401);
const items = [];
let cursor;
do {
const r = await env.BACKUPS.list({ prefix: 'backups/', cursor, include: ['customMetadata'] });
for (const o of r.objects) if (backupAllowed(c, o.key)) items.push({ key: o.key, size: o.size, uploaded: o.uploaded, meta: o.customMetadata || {} });
cursor = r.truncated ? r.cursor : undefined;
} while (cursor);
items.sort((a, b) => (a.key < b.key ? 1 : -1));
return json({ items });
}
async function handleBackupGet(request, env, url) {
if (!env.BACKUPS) return json({ error: 'r2_not_configured' }, 501);
const c = await backupClaims(request);
if (!c) return json({ error: 'Unauthorized' }, 401);
const key = url.searchParams.get('key') || '';
if (!key.startsWith('backups/') || !backupAllowed(c, key)) return json({ error: 'Forbidden' }, 403);
const obj = await env.BACKUPS.get(key);
if (!obj) return json({ error: 'not_found' }, 404);
return new Response(obj.body, { headers: { 'Content-Type': 'application/gzip', ...CORS_HEADERS } });
}
async function pruneBackups(env) {
if (!env.BACKUPS) return;
const cutoff = gazaDay(Date.now() - BACKUP_KEEP_DAYS * 86400 * 1000);
const old = [];
let cursor;
do {
const r = await env.BACKUPS.list({ prefix: 'backups/', cursor });
for (const o of r.objects) { const d = o.key.split('/')[1] || ''; if (d && d < cutoff) old.push(o.key); }
cursor = r.truncated ? r.cursor : undefined;
} while (cursor);
for (let i = 0; i < old.length; i += 1000) await env.BACKUPS.delete(old.slice(i, i + 1000));
}

/* ══════════════ خادم الدخول الآمن ══════════════ */
const _fails = new Map(); // حماية بسيطة من التخمين داخل نفس النسخة: 8 محاولات خاطئة → قفل 10 دقائق

async function readJson(request) {
try { return await request.json(); } catch { return {}; }
}
function cleanUsername(u) {
return String(u ?? '').replace(/[​-‏‪-‮⁦-⁩﻿ ]/g, '')
.replace(/[٠-٩]/g, d => String(d.charCodeAt(0) - 1632)).replace(/[۰-۹]/g, d => String(d.charCodeAt(0) - 1776)).trim();
}
async function findUser(saToken, username) {
const tryValue = async value => {
const resp = await fetch(`${FS_BASE}:runQuery`, {
method: 'POST',
headers: { 'Authorization': `Bearer ${saToken}`, 'Content-Type': 'application/json' },
body: JSON.stringify({ structuredQuery: { from: [{ collectionId: 'users' }],
where: { fieldFilter: { field: { fieldPath: 'username' }, op: 'EQUAL', value } }, limit: 1 } })
});
if (!resp.ok) throw new Error(`users query ${resp.status}`);
const arr = await resp.json();
const hit = (Array.isArray(arr) ? arr : []).find(r => r.document);
if (!hit) return null;
const obj = decodeFields(hit.document.fields || {});
obj.id = obj.id || hit.document.name.split('/').pop();
return obj;
};
let u = await tryValue({ stringValue: username });
if (!u && /^\d+$/.test(username)) u = await tryValue({ integerValue: username });
return u;
}
function hasPw(u) { return !!(u && u.salt && (u.verifier || u.passwordHash)); }
async function sha256Hex(str) {
const b = await crypto.subtle.digest('SHA-256', strBytes(str));
return [...new Uint8Array(b)].map(x => x.toString(16).padStart(2, '0')).join('');
}
function safeEq(a, b) {
a = String(a || ''); b = String(b || '');
if (a.length !== b.length) return false;
let r = 0;
for (let i = 0; i < a.length; i++) r |= a.charCodeAt(i) ^ b.charCodeAt(i);
return r === 0;
}
async function hashMatches(user, hash) {
if (typeof hash !== 'string' || !/^[0-9a-f]{64}$/.test(hash)) return false;
if (user.verifier) return safeEq(await sha256Hex('grcs:v1:' + hash), user.verifier);
if (user.passwordHash) return safeEq(hash, user.passwordHash);
return false;
}
function fnv1a(str) {
let h = 0x811c9dc5;
for (let i = 0; i < str.length; i++) { h ^= str.charCodeAt(i); h = Math.imul(h, 0x01000193); }
return (h >>> 0).toString(16).padStart(8, '0');
}
// يطابق famDocId في التطبيق حرفياً — مستند أسرة المستفيد
function famDocId(fid) {
const s = String(fid ?? '');
return /^[A-Za-z0-9_-]{1,120}$/.test(s) ? 'f_' + s : 'fh_' + fnv1a(s) + fnv1a(s + '#');
}
function claimsFor(u) {
const role = String(u.role || '');
const camp = role === 'admin' ? '' : String(u.campId || '');
const fams = role === 'beneficiary'
? [famDocId(u.familyId || u.username), u.personId ? 'i_' + u.personId : ''].filter(Boolean)
: [];
return { role, camp, fams };
}
function publicUser(u) {
const { passwordPlain, ...rest } = u;
return rest;
}
let _signKey = null;
async function signKey(env) {
if (_signKey) return _signKey;
const sa = JSON.parse(env.FIREBASE_SA);
const pemBody = sa.private_key.replace(/-----[^-]+-----/g, '').replace(/\s/g, '');
const keyData = Uint8Array.from(atob(pemBody), c => c.charCodeAt(0));
_signKey = await crypto.subtle.importKey('pkcs8', keyData.buffer, { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' }, false, ['sign']);
return _signKey;
}
async function mintCustomToken(env, uid, claims) {
const sa = JSON.parse(env.FIREBASE_SA);
const now = Math.floor(Date.now() / 1000);
const header = { alg: 'RS256', typ: 'JWT' };
const payload = { iss: sa.client_email, sub: sa.client_email, aud: CUSTOM_TOKEN_AUD, iat: now, exp: now + 3600, uid: String(uid).slice(0, 128), claims };
const unsigned = b64url(strBytes(JSON.stringify(header))) + '.' + b64url(strBytes(JSON.stringify(payload)));
const sig = await crypto.subtle.sign('RSASSA-PKCS1-v1_5', await signKey(env), strBytes(unsigned));
return unsigned + '.' + b64url(new Uint8Array(sig));
}
let _cfg = null;
async function appConfig(env) {
if (_cfg && Date.now() - _cfg.at < 60000) return _cfg.data;
let data = {};
try {
const saToken = await getServiceAccountToken(env);
const resp = await fetch(`${FS_BASE}/config/app`, { headers: { 'Authorization': `Bearer ${saToken}` } });
if (resp.ok) data = decodeFields((await resp.json()).fields || {});
} catch (e) { console.error('config read:', e.message); }
_cfg = { at: Date.now(), data };
return data;
}
function tooMany(username) {
const f = _fails.get(username);
return !!(f && f.n >= 8 && Date.now() - f.t < 10 * 60 * 1000);
}
function noteFail(username) {
const f = _fails.get(username);
const fresh = !f || Date.now() - f.t > 10 * 60 * 1000;
_fails.set(username, { n: fresh ? 1 : f.n + 1, t: fresh ? Date.now() : f.t });
if (_fails.size > 5000) _fails.clear();
}

async function handleSalt(request, env) {
const body = await readJson(request);
const username = cleanUsername(body.username);
if (!username) return json({ error: 'not_found' });
const user = await findUser(await getServiceAccountToken(env), username);
if (!user) return json({ error: 'not_found' });
if (!hasPw(user)) return json({ error: 'unset', user: { id: user.id, username: user.username, fullName: user.fullName || '' } });
return json({ salt: user.salt });
}

async function handleLogin(request, env) {
const body = await readJson(request);
const username = cleanUsername(body.username);
if (!username) return json({ error: 'not_found' });
if (tooMany(username)) return json({ error: 'locked' });
const user = await findUser(await getServiceAccountToken(env), username);
if (!user) return json({ error: 'not_found' });
if (user.isActive === false) return json({ error: 'inactive' });
if (!hasPw(user)) return json({ error: 'unset', user: { id: user.id, username: user.username, fullName: user.fullName || '' } });
if (!(await hashMatches(user, body.hash))) {
noteFail(username);
return json({ error: 'bad_password', salt: user.salt });
}
_fails.delete(username);
const token = await mintCustomToken(env, user.id, claimsFor(user));
const cfg = await appConfig(env);
return json({ token, user: publicUser(user), secV: Number(cfg.secV) || 0 });
}

async function handleActivate(request, env) {
const body = await readJson(request);
const username = cleanUsername(body.username);
const hash = String(body.hash || ''), salt = String(body.salt || ''), pw = String(body.pw || '');
if (!/^[0-9a-f]{64}$/.test(hash) || salt.length < 16 || pw.length < 6) return json({ error: 'invalid' }, 400);
const saToken = await getServiceAccountToken(env);
const user = await findUser(saToken, username);
if (!user) return json({ error: 'not_found' });
if (user.isActive === false) return json({ error: 'inactive' });
if (hasPw(user)) return json({ error: 'already' });
const cfg = await appConfig(env);
const patch = { salt, verifier: await sha256Hex('grcs:v1:' + hash), pwUpdatedAt: Date.now() };
if (!(Number(cfg.secV) >= 2)) patch.passwordHash = hash;
await firestorePatch(saToken, `users/${user.id}`, patch);
await firestoreSet(saToken, `creds/${user.id}`, {
uid: user.id, pw, username: String(user.username || ''), role: String(user.role || ''), campId: String(user.campId || ''),
fullName: String(user.fullName || ''), updatedAt: Date.now(), by: user.id
});
const merged = { ...user, ...patch };
const token = await mintCustomToken(env, user.id, claimsFor(merged));
return json({ token, user: publicUser(merged), secV: Number(cfg.secV) || 0 });
}

/* ── التحقق من رمز دخول Firebase (للإشعارات من الأدمن) ── */
let _jwks = null;
async function securetokenKeys() {
if (_jwks && Date.now() - _jwks.at < 3600 * 1000) return _jwks.keys;
const resp = await fetch('https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com');
if (!resp.ok) throw new Error('jwks ' + resp.status);
const data = await resp.json();
_jwks = { at: Date.now(), keys: data.keys || [] };
return _jwks.keys;
}
async function verifyIdToken(token) {
try {
const [h, p, s] = token.split('.');
const header = JSON.parse(new TextDecoder().decode(b64urlDecode(h)));
const payload = JSON.parse(new TextDecoder().decode(b64urlDecode(p)));
if (header.alg !== 'RS256') return null;
const jwk = (await securetokenKeys()).find(k => k.kid === header.kid);
if (!jwk) return null;
const key = await crypto.subtle.importKey('jwk', { kty: jwk.kty, n: jwk.n, e: jwk.e, alg: 'RS256', ext: true },
{ name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' }, false, ['verify']);
const ok = await crypto.subtle.verify('RSASSA-PKCS1-v1_5', key, b64urlDecode(s), strBytes(`${h}.${p}`));
const now = Math.floor(Date.now() / 1000);
if (!ok || payload.aud !== FIREBASE_PROJECT || payload.iss !== `https://securetoken.google.com/${FIREBASE_PROJECT}` || payload.exp < now) return null;
return payload;
} catch { return null; }
}
async function isPushAuthorized(request, env) {
const auth = request.headers.get('Authorization') || '';
if (auth.startsWith('Bearer ') && auth.split('.').length === 3) {
const claims = await verifyIdToken(auth.slice(7));
if (claims && claims.role === 'admin') return true;
}
return false;
}

/* ── Register — WebToApp يحفظ FCM token (Android نيتيف) ─────────── */
async function handleRegister(request, env) {
let body = {};
try { body = await request.json(); } catch {
try {
const text = await request.text();
text.split('&').forEach(p => {
const [k, v] = p.split('=');
if (k && v) body[decodeURIComponent(k)] = decodeURIComponent(v);
});
} catch {}
}

const token = body.token || body.registration_id || body.fcm_token
|| body.fcmToken || body.registrationId || body.deviceToken
|| Object.values(body).find(v => typeof v === 'string' && v.length > 50);

if (!token) {
console.error('register: لا يوجد token في الطلب', JSON.stringify(body).slice(0, 200));
return json({ error: 'token field required', received: Object.keys(body) }, 400);
}

const doc = {
token,
userId:    String(body.userId    || body.user_id    || ''),
role:      String(body.role      || ''),
campId:    String(body.campId    || body.camp_id    || ''),
device:    String(body.device    || body.userAgent  || '').slice(0, 140),
updatedAt: Date.now(),
source:    'webtoapp_fcm'
};

try {
const saToken = await getServiceAccountToken(env);
await firestoreSet(saToken, `fcmTokens/${sanitizeKey(token)}`, doc);
return json({ success: true, registered: token.slice(0, 20) + '...' });
} catch (e) {
console.error('register: Firestore error', e.message);
return json({ error: 'storage error', detail: e.message }, 500);
}
}

/* ── Register Web Push — متصفح PWA يحفظ PushSubscription (iOS 16.4+, Chrome, Firefox) ── */
async function handleRegisterWebPush(request, env) {
let body = {};
try { body = await request.json(); } catch { return json({ error: 'invalid JSON body' }, 400); }

const sub = body.subscription;
if (!sub || !sub.endpoint || !sub.keys || !sub.keys.p256dh || !sub.keys.auth) {
return json({ error: 'subscription object غير صالح — endpoint وkeys.p256dh وkeys.auth مطلوبة' }, 400);
}

const doc = {
endpoint:  sub.endpoint,
p256dh:    sub.keys.p256dh,
auth:      sub.keys.auth,
userId:    String(body.userId || ''),
role:      String(body.role   || ''),
campId:    String(body.campId || ''),
updatedAt: Date.now(),
source:    'web_push'
};

try {
const saToken = await getServiceAccountToken(env);
await firestoreSet(saToken, `webPushSubs/${sanitizeKey(sub.endpoint)}`, doc);
return json({ success: true });
} catch (e) {
console.error('register-webpush: Firestore error', e.message);
return json({ error: 'storage error', detail: e.message }, 500);
}
}

/* ── Push — الأدمن يرسل إشعار لكل الأجهزة (Android FCM + iOS/PWA Web Push معاً) ── */
async function handlePush(request, env) {
let body = {};
try { body = await request.json(); } catch { return json({ error: 'invalid JSON body' }, 400); }

const title   = String(body.title   || '').trim();
const message = String(body.message || body.body || '').trim();
if (!title) return json({ error: 'title مطلوب' }, 400);

let saToken;
try {
saToken = await getServiceAccountToken(env);
} catch (e) {
return json({ error: 'تعذّر التوثق بـFirebase SA', detail: e.message }, 500);
}

let fcmDocs = [], webPushDocs = [];
try {
fcmDocs = await firestoreList(saToken, 'fcmTokens');
} catch (e) {
return json({ error: 'تعذّر جلب قائمة أجهزة Android', detail: e.message }, 500);
}
try {
webPushDocs = await firestoreList(saToken, 'webPushSubs');
} catch (e) {
console.error('تعذّر جلب قائمة اشتراكات Web Push:', e.message); // لا يوقف إرسال FCM
}

const fcmTokens  = fcmDocs.map(d => d.token).filter(t => t && t.length > 10);
const webPushSubs = webPushDocs.filter(d => d.endpoint && d.p256dh && d.auth);

if (!fcmTokens.length && !webPushSubs.length) {
return json({ sent: 0, failed: 0, cleaned: 0, note: 'لا يوجد أجهزة مسجّلة بعد' });
}

let sent = 0, failed = 0;
const toCleanFcm = [], toCleanWebPush = [];

// قناة 1: FCM (Android عبر WebToApp)
for (const token of fcmTokens) {
const result = await sendFcmMessage(saToken, token, title, message);
if (result.success) sent++;
else { failed++; if (result.shouldClean) toCleanFcm.push(token); }
}

// قناة 2: Web Push (iOS Safari/PWA + أي متصفح قياسي)
let vapidPrivateJwk = null;
try { vapidPrivateJwk = JSON.parse(env.VAPID_PRIVATE_JWK); } catch {}
if (vapidPrivateJwk) {
for (const sub of webPushSubs) {
const subscription = { endpoint: sub.endpoint, keys: { p256dh: sub.p256dh, auth: sub.auth } };
const result = await sendWebPush(subscription, { title, body: message }, vapidPrivateJwk);
if (result.success) sent++;
else { failed++; if (result.shouldClean) toCleanWebPush.push(sub.endpoint); }
}
} else if (webPushSubs.length) {
console.error(`VAPID_PRIVATE_JWK غير مضبوط كـsecret — تعذّر إرسال Web Push لـ${webPushSubs.length} جهاز`);
}

// تنظيف التوكنات/الاشتراكات الميتة من الطرفين
for (const token of toCleanFcm) { try { await firestoreDelete(saToken, `fcmTokens/${sanitizeKey(token)}`); } catch {} }
for (const endpoint of toCleanWebPush) { try { await firestoreDelete(saToken, `webPushSubs/${sanitizeKey(endpoint)}`); } catch {} }

return json({
sent, failed,
cleaned: toCleanFcm.length + toCleanWebPush.length,
total: fcmTokens.length + webPushSubs.length
});
}

/* ── FCM HTTP v1 (Android) ──────────────────────────────────────── */
async function sendFcmMessage(accessToken, token, title, body) {
try {
const resp = await fetch(
`https://fcm.googleapis.com/v1/projects/${FIREBASE_PROJECT}/messages:send`,
{
method: 'POST',
headers: {
'Authorization': `Bearer ${accessToken}`,
'Content-Type':  'application/json',
},
body: JSON.stringify({
message: {
token,
notification: { title, body: body || '' },
android: { priority: 'high', notification: { sound: 'default' } }
}
})
}
);
if (resp.ok) return { success: true };

let errData = {};
try { errData = await resp.json(); } catch {}
const errCode   = errData?.error?.status || '';
const errDetail = (errData?.error?.details || []).map(d => d.errorCode).join(',');
const isDeadToken = ['UNREGISTERED', 'INVALID_ARGUMENT', 'NOT_FOUND']
.some(c => errCode.includes(c) || errDetail.includes(c));

return { success: false, shouldClean: isDeadToken };
} catch {
return { success: false, shouldClean: false };
}
}

/* ── Web Push RFC 8291 (iOS Safari 16.4+, Chrome, Firefox) ────────
تشفير aes128gcm + توقيع VAPID (ES256). تم التحقق من صحة هذا التنفيذ
مقابل مكتبة web-push المرجعية قبل النشر — فك تشفير متطابق 100%. */
async function sendWebPush(subscription, payload, vapidPrivateJwk) {
try {
const { endpoint, keys } = subscription;
const uaPublicRaw = b64urlDecode(keys.p256dh);
const authSecret  = b64urlDecode(keys.auth);

const asKeyPair   = await crypto.subtle.generateKey({ name: 'ECDH', namedCurve: 'P-256' }, true, ['deriveBits']);
const asPublicRaw = new Uint8Array(await crypto.subtle.exportKey('raw', asKeyPair.publicKey));

const uaPublicKey = await crypto.subtle.importKey('raw', uaPublicRaw, { name: 'ECDH', namedCurve: 'P-256' }, false, []);
const ecdhSecret  = new Uint8Array(await crypto.subtle.deriveBits({ name: 'ECDH', public: uaPublicKey }, asKeyPair.privateKey, 256));

const prkKey  = await hkdfExtract(authSecret, ecdhSecret);
const keyInfo = concatBytes(strBytes('WebPush: info\0'), uaPublicRaw, asPublicRaw);
const ikm2    = await hkdfExpand(prkKey, keyInfo, 32);

const salt  = crypto.getRandomValues(new Uint8Array(16));
const prk   = await hkdfExtract(salt, ikm2);
const cek   = await hkdfExpand(prk, strBytes('Content-Encoding: aes128gcm\0'), 16);
const nonce = await hkdfExpand(prk, strBytes('Content-Encoding: nonce\0'), 12);

const plaintext = strBytes(JSON.stringify(payload));
const padded    = concatBytes(plaintext, new Uint8Array([2])); // بايت "آخر سجل" (RFC 8188)
const cekKey    = await crypto.subtle.importKey('raw', cek, 'AES-GCM', false, ['encrypt']);
const ciphertext = new Uint8Array(await crypto.subtle.encrypt({ name: 'AES-GCM', iv: nonce }, cekKey, padded));

const header = concatBytes(salt, u32be(4096), new Uint8Array([asPublicRaw.length]), asPublicRaw);
const reqBody = concatBytes(header, ciphertext);

const endpointUrl = new URL(endpoint);
const aud = `${endpointUrl.protocol}//${endpointUrl.host}`;
const vapidJwt = await signVapidJwt(vapidPrivateJwk, aud);

const resp = await fetch(endpoint, {
method: 'POST',
headers: {
'Content-Type':     'application/octet-stream',
'Content-Encoding': 'aes128gcm',
'TTL':               '86400',
'Urgency':            'high',
'Authorization':      `vapid t=${vapidJwt}, k=${VAPID_PUBLIC_KEY}`
},
body: reqBody
});

if (resp.ok) return { success: true };
// 404/410 = الاشتراك لم يعد صالحاً (المستخدم أزال التطبيق أو ألغى الإذن)
return { success: false, shouldClean: resp.status === 404 || resp.status === 410 };
} catch (e) {
console.error('sendWebPush error:', e.message);
return { success: false, shouldClean: false };
}
}

async function signVapidJwt(privateJwk, aud) {
const header  = { alg: 'ES256', typ: 'JWT' };
const now     = Math.floor(Date.now() / 1000);
const payload = { aud, exp: now + 12 * 3600, sub: VAPID_SUBJECT };

const unsigned = b64url(strBytes(JSON.stringify(header))) + '.' + b64url(strBytes(JSON.stringify(payload)));
const key = await crypto.subtle.importKey('jwk', privateJwk, { name: 'ECDSA', namedCurve: 'P-256' }, false, ['sign']);
const sig = await crypto.subtle.sign({ name: 'ECDSA', hash: 'SHA-256' }, key, strBytes(unsigned));
return unsigned + '.' + b64url(new Uint8Array(sig));
}

/* ── HKDF عبر HMAC-SHA256 يدوياً (RFC 5869) — لازمة لتشفير Web Push أعلاه ── */
async function hmacSha256(keyBytes, dataBytes) {
const key = await crypto.subtle.importKey('raw', keyBytes, { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']);
return new Uint8Array(await crypto.subtle.sign('HMAC', key, dataBytes));
}
async function hkdfExtract(salt, ikm) { return hmacSha256(salt, ikm); }
async function hkdfExpand(prk, info, length) {
const t = await hmacSha256(prk, concatBytes(info, new Uint8Array([1])));
return t.slice(0, length);
}

/* ── Service Account — token يغطي Firestore + FCM بـscope واحد ──── */
let _saTok = null;
async function getServiceAccountToken(env) {
if (_saTok && Date.now() < _saTok.exp) return _saTok.token;
const sa  = JSON.parse(env.FIREBASE_SA);
const jwt = await makeJwt(sa);

const resp = await fetch('https://oauth2.googleapis.com/token', {
method: 'POST',
headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
body: new URLSearchParams({
grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer',
assertion:  jwt
})
});

if (!resp.ok) {
const err = await resp.text();
throw new Error(`OAuth error ${resp.status}: ${err.slice(0, 200)}`);
}
const data = await resp.json();
if (!data.access_token) throw new Error('No access_token in OAuth response');
_saTok = { token: data.access_token, exp: Date.now() + Math.max(60, (data.expires_in || 3600) - 300) * 1000 };
return data.access_token;
}

async function makeJwt(sa) {
const encB64url = obj =>
btoa(JSON.stringify(obj))
.replace(/=/g, '').replace(/\+/g, '-').replace(/\//g, '_');

const now     = Math.floor(Date.now() / 1000);
const header  = { alg: 'RS256', typ: 'JWT' };
const payload = {
iss:   sa.client_email,
scope: 'https://www.googleapis.com/auth/cloud-platform',
aud:   'https://oauth2.googleapis.com/token',
exp:   now + 3600,
iat:   now,
};

const unsigned = `${encB64url(header)}.${encB64url(payload)}`;
const pemBody  = sa.private_key.replace(/-----[^-]+-----/g, '').replace(/\s/g, '');
const keyData  = Uint8Array.from(atob(pemBody), c => c.charCodeAt(0));

const key = await crypto.subtle.importKey(
'pkcs8', keyData.buffer,
{ name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' },
false, ['sign']
);

const sig    = await crypto.subtle.sign('RSASSA-PKCS1-v1_5', key, new TextEncoder().encode(unsigned));
const sigB64 = btoa(String.fromCharCode(...new Uint8Array(sig)))
.replace(/=/g, '').replace(/\+/g, '-').replace(/\//g, '_');

return `${unsigned}.${sigB64}`;
}

/* ── Firestore REST — كل العمليات بـBearer token (لا API key) ────── */
async function firestoreSet(accessToken, path, data) {
const resp = await fetch(`${FS_BASE}/${path}`, {
method:  'PATCH',
headers: { 'Authorization': `Bearer ${accessToken}`, 'Content-Type': 'application/json' },
body:    JSON.stringify(toFsDoc(data))
});
if (!resp.ok) {
const err = await resp.text();
throw new Error(`Firestore PATCH ${path}: ${resp.status} ${err.slice(0, 200)}`);
}
return resp.json();
}

async function firestoreDelete(accessToken, path) {
const resp = await fetch(`${FS_BASE}/${path}`, {
method:  'DELETE',
headers: { 'Authorization': `Bearer ${accessToken}` }
});
if (!resp.ok && resp.status !== 404) {
throw new Error(`Firestore DELETE ${path}: ${resp.status}`);
}
}

async function firestoreList(accessToken, collection, pageSize = 300) {
const resp = await fetch(`${FS_BASE}/${collection}?pageSize=${pageSize}`, {
headers: { 'Authorization': `Bearer ${accessToken}` }
});
if (!resp.ok) {
const err = await resp.text();
throw new Error(`Firestore LIST ${collection}: ${resp.status} ${err.slice(0, 100)}`);
}
const data = await resp.json();
return (data.documents || []).map(doc => fromFsDoc(doc.fields || {}));
}

async function firestorePatch(accessToken, path, data) {
const mask = Object.keys(data).map(k => 'updateMask.fieldPaths=' + encodeURIComponent(k)).join('&');
const resp = await fetch(`${FS_BASE}/${path}?${mask}`, {
method:  'PATCH',
headers: { 'Authorization': `Bearer ${accessToken}`, 'Content-Type': 'application/json' },
body:    JSON.stringify(toFsDoc(data))
});
if (!resp.ok) {
const err = await resp.text();
throw new Error(`Firestore PATCH(mask) ${path}: ${resp.status} ${err.slice(0, 200)}`);
}
}
function decodeValue(v) {
if (!v) return null;
if ('stringValue' in v) return v.stringValue;
if ('integerValue' in v) return Number(v.integerValue);
if ('doubleValue' in v) return v.doubleValue;
if ('booleanValue' in v) return v.booleanValue;
if ('nullValue' in v) return null;
if ('timestampValue' in v) return Date.parse(v.timestampValue);
if ('mapValue' in v) return decodeFields(v.mapValue.fields || {});
if ('arrayValue' in v) return (v.arrayValue.values || []).map(decodeValue);
return null;
}
function decodeFields(fields) {
const out = {};
for (const k in fields) out[k] = decodeValue(fields[k]);
return out;
}

/* ── Firestore encoding / decoding ──────────────────────────────── */
function toFsDoc(obj) {
const fields = {};
for (const [k, v] of Object.entries(obj)) {
if (typeof v === 'string')  fields[k] = { stringValue: v };
else if (typeof v === 'number' && Number.isInteger(v)) fields[k] = { integerValue: String(v) };
else if (typeof v === 'number')  fields[k] = { doubleValue: v };
else if (typeof v === 'boolean') fields[k] = { booleanValue: v };
else fields[k] = { nullValue: null };
}
return { fields };
}

function fromFsDoc(fields) {
const obj = {};
for (const [k, v] of Object.entries(fields)) {
if      (v.stringValue  !== undefined) obj[k] = v.stringValue;
else if (v.integerValue !== undefined) obj[k] = Number(v.integerValue);
else if (v.doubleValue  !== undefined) obj[k] = v.doubleValue;
else if (v.booleanValue !== undefined) obj[k] = v.booleanValue;
else obj[k] = null;
}
return obj;
}

/* ── ترميز/تشفير عامة ────────────────────────────────────────────── */
function concatBytes(...arrs) {
const len = arrs.reduce((a, b) => a + b.length, 0);
const out = new Uint8Array(len);
let off = 0;
for (const a of arrs) { out.set(a, off); off += a.length; }
return out;
}
function strBytes(s) { return new TextEncoder().encode(s); }
function u32be(n) {
const b = new Uint8Array(4);
new DataView(b.buffer).setUint32(0, n, false);
return b;
}
function b64url(bytes) {
let bin = '';
for (const b of bytes) bin += String.fromCharCode(b);
return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}
function b64urlDecode(str) {
str = str.replace(/-/g, '+').replace(/_/g, '/');
while (str.length % 4) str += '=';
const bin = atob(str);
const out = new Uint8Array(bin.length);
for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
return out;
}

/* ── Helpers ─────────────────────────────────────────────────────── */
function json(data, status = 200) {
return new Response(JSON.stringify(data), {
status,
headers: { 'Content-Type': 'application/json', ...CORS_HEADERS }
});
}

function sanitizeKey(token) {
return token.replace(/[/\\]/g, '_').slice(0, 1500);
}

/* ── إشعار فوري لكل رسالة (v3.4.0) ─────────────────────────────── */
const PUSH_DIRECT_MAX = 30;      // حد الطلبات الفرعية في الخطة المجانية 50 لكل استدعاء
const PUSH_MAX_AGE_MS = 15 * 60 * 1000;
const STAFF = ['delegate', 'dataentry'];

async function bearerClaims(request) {
const auth = request.headers.get('Authorization') || '';
if (!auth.startsWith('Bearer ')) return null;
const c = await verifyIdToken(auth.slice(7));
if (!c) return null;
c.uid = String(c.user_id || c.sub || '');
return c.uid ? c : null;
}

/** حقل جمهور واحد لكل جهاز (admin | staff_<مخيم> | ben_<مخيم>) حتى يكون كل استعلام على حقل واحد بلا فهارس مركّبة. */
function audOf(c) { return c.role === 'admin' ? 'admin' : (STAFF.includes(c.role) ? 'staff_' : 'ben_') + String(c.camp || ''); }

/** اسم موضوع FCM آمن: الحروف المسموحة فقط. */
function topicName(kind, camp) { return `grcs_${kind}_${String(camp || '').replace(/[^A-Za-z0-9_.~-]/g, '_')}`.slice(0, 200); }

/** المواضيع التي يشترك بها جهاز حسب رمز صاحبه (يحسبها الخادم ويعيدها للجهاز). */
function topicsFor(c) {
if (c.role === 'admin') return [topicName('admins', 'all'), topicName('staff', 'all')];
if (STAFF.includes(c.role) && c.camp) return [topicName('staff', c.camp), topicName('staff', 'all')];
if (c.role === 'beneficiary' && c.camp) return [topicName('ben', c.camp)];
return [];
}

async function handlePushRegister(request, env) {
const c = await bearerClaims(request);
if (!c) return json({ error: 'Unauthorized' }, 401);
const body = await readJson(request);
const base = { uid: c.uid, role: String(c.role || ''), campId: String(c.camp || ''), aud: audOf(c), grp: c.role === 'admin' ? 'admin' : STAFF.includes(c.role) ? 'staff' : 'ben', updatedAt: Date.now(), device: String(body.device || '').slice(0, 140) };
const sa = await getServiceAccountToken(env);
if (typeof body.token === 'string' && body.token.length > 50) {
await firestoreSet(sa, `pushTokens/${sanitizeKey(body.token)}`, { ...base, kind: 'fcm', token: body.token });
} else if (body.subscription && body.subscription.endpoint && body.subscription.keys && body.subscription.keys.p256dh && body.subscription.keys.auth) {
const sub = body.subscription;
await firestoreSet(sa, `pushTokens/${sanitizeKey(sub.endpoint)}`, { ...base, kind: 'web', endpoint: sub.endpoint, p256dh: sub.keys.p256dh, auth: sub.keys.auth });
} else return json({ error: 'token أو subscription مطلوب' }, 400);
return json({ success: true, topics: topicsFor(c) });
}

async function handlePushUnregister(request, env) {
const c = await bearerClaims(request);
if (!c) return json({ error: 'Unauthorized' }, 401);
const body = await readJson(request);
const key = body.token || (body.subscription && body.subscription.endpoint) || body.endpoint;
if (typeof key !== 'string' || !key) return json({ error: 'token مطلوب' }, 400);
const sa = await getServiceAccountToken(env);
const doc = await firestoreGet(sa, `pushTokens/${sanitizeKey(key)}`);
if (doc && doc.uid === c.uid) await firestoreDelete(sa, `pushTokens/${sanitizeKey(key)}`);
return json({ success: true, topics: topicsFor(c) });
}

/**
 * من يستلم الرسالة: يُحسب من مسار الرسالة ومحتواها المقروء من Firestore ومن رمز المرسل.
 * يعيد {error} عند عدم الصلاحية، أو {filters, topic, title, text, thread, camp}.
 */
function pushAudience(path, msg, c) {
const m = /^(?:camps\/([^/]+)\/(messages|benMessages)|globalMessages\/global\/messages)\/([^/]+)$/.exec(String(path || ''));
if (!m || !msg) return { error: 'bad_path' };
if (String(msg.senderId || '') !== c.uid) return { error: 'not_sender' };
const ts = Number(msg.timestamp || msg.st || 0);
if (!ts || Math.abs(Date.now() - ts) > PUSH_MAX_AGE_MS) return { error: 'stale' };
const camp = m[1] || '', coll = m[2] || 'global';
const admin = c.role === 'admin', staff = STAFF.includes(c.role);
if (!admin && camp && c.camp !== camp) return { error: 'forbidden' };
const title = String(msg.senderName || 'رسالة جديدة').slice(0, 80);
const text = String(msg.text || '').slice(0, 240);
const thread = String(msg.threadId || camp || 'global');
if (coll === 'global') {
if (!admin && !staff) return { error: 'forbidden' };
return { filters: [[['grp', 'IN', ['admin', 'staff']]]], topic: topicName('staff', 'all'), title, text, thread, camp: 'global' };
}
if (coll === 'messages') {
if (!admin && !staff) return { error: 'forbidden' };
return { filters: [[['aud', 'EQUAL', 'staff_' + camp]], [['aud', 'EQUAL', 'admin']]], topic: null, title, text, thread, camp };
}
const ben = /^ben_(.+)$/.exec(thread);
if (!ben) return { error: 'bad_thread' };
if (c.role === 'beneficiary') {
if (ben[1] !== c.uid) return { error: 'forbidden' };
return { filters: [[['aud', 'EQUAL', 'staff_' + camp]], [['aud', 'EQUAL', 'admin']]], topic: topicName('staff', camp), title, text, thread, camp };
}
if (!admin && !staff) return { error: 'forbidden' };
return { filters: [[['uid', 'EQUAL', ben[1]]]], topic: null, title, text, thread, camp };
}

/** بث لكل مستفيدي مخيم: موضوع FCM بنص عام، فلا يكشف النص لمشترك دخيل. */
function broadcastAudience(camp, c) {
if (!camp) return { error: 'bad_camp' };
if (!(c.role === 'admin' || (STAFF.includes(c.role) && c.camp === camp))) return { error: 'forbidden' };
return { filters: [], topic: topicName('ben', camp), title: 'رسالة من إدارة المخيم', text: 'لديك رسالة جديدة، افتح التطبيق لقراءتها', thread: 'ben', camp, generic: true };
}

async function handlePushNotify(request, env) {
const c = await bearerClaims(request);
if (!c) return json({ error: 'Unauthorized' }, 401);
const body = await readJson(request);
const sa = await getServiceAccountToken(env);
let aud;
if (body.broadcast) aud = broadcastAudience(String(body.camp || ''), c);
else aud = pushAudience(body.path, await firestoreGet(sa, String(body.path || '')), c);
if (aud.error) return json({ error: aud.error }, aud.error === 'forbidden' || aud.error === 'not_sender' ? 403 : 400);

const seen = new Set(), docs = [];
for (const group of aud.filters) {
for (const d of await firestoreQuery(sa, 'pushTokens', group, 200)) {
const key = d.token || d.endpoint;
if (!key || seen.has(key) || d.uid === c.uid) continue;
seen.add(key); docs.push(d);
}
}
const data = { type: 'msg', title: aud.title, body: aud.generic ? aud.text : aud.text, thread: aud.thread, camp: aud.camp, path: String(body.path || '') };
let sent = 0, failed = 0, viaTopic = false;
const dead = [];
// جمهور كبير: موضوع واحد بنص عام بدل مئات الطلبات
if (aud.topic && (aud.generic || docs.length > PUSH_DIRECT_MAX)) {
const r = await sendFcmData(sa, { topic: aud.topic }, { ...data, body: aud.generic ? aud.text : 'لديك رسالة جديدة' });
viaTopic = true; if (r.success) sent++; else failed++;
} else {
let vapid = null; try { vapid = JSON.parse(env.VAPID_PRIVATE_JWK); } catch {}
const list = docs.sort((a, b) => (b.updatedAt || 0) - (a.updatedAt || 0)).slice(0, PUSH_DIRECT_MAX);
const results = await Promise.all(list.map(d => d.kind === 'web'
? (vapid ? sendWebPush({ endpoint: d.endpoint, keys: { p256dh: d.p256dh, auth: d.auth } }, { title: data.title, body: data.body, tag: data.thread }, vapid) : { success: false })
: sendFcmData(sa, { token: d.token }, data)));
results.forEach((r, i) => { if (r.success) sent++; else { failed++; if (r.shouldClean) dead.push(list[i].token || list[i].endpoint); } });
}
for (const k of dead.slice(0, 8)) { try { await firestoreDelete(sa, `pushTokens/${sanitizeKey(k)}`); } catch {} }
return json({ sent, failed, cleaned: Math.min(dead.length, 8), topic: viaTopic });
}

/** رسالة بيانات عالية الأولوية: التطبيق يعرضها بنفسه (يجمّع المحادثة ويفتحها عند النقر). */
async function sendFcmData(accessToken, target, data) {
try {
const resp = await fetch(`https://fcm.googleapis.com/v1/projects/${FIREBASE_PROJECT}/messages:send`, {
method: 'POST',
headers: { 'Authorization': `Bearer ${accessToken}`, 'Content-Type': 'application/json' },
body: JSON.stringify({ message: { ...target, data: Object.fromEntries(Object.entries(data).map(([k, v]) => [k, String(v ?? '')])), android: { priority: 'HIGH', ttl: '86400s' } } })
});
if (resp.ok) return { success: true };
let err = {}; try { err = await resp.json(); } catch {}
const code = err?.error?.status || '', detail = (err?.error?.details || []).map(d => d.errorCode).join(',');
return { success: false, shouldClean: ['UNREGISTERED', 'NOT_FOUND'].some(x => code.includes(x) || detail.includes(x)) };
} catch { return { success: false, shouldClean: false }; }
}

async function firestoreGet(accessToken, path) {
if (!/^[A-Za-z0-9_\-/]+$/.test(path.replace(/[^\x00-\x7F]/g, '_'))) return null;
const resp = await fetch(`${FS_BASE}/${path}`, { headers: { 'Authorization': `Bearer ${accessToken}` } });
if (resp.status === 404) return null;
if (!resp.ok) throw new Error(`Firestore GET ${resp.status}`);
const d = await resp.json();
return decodeFields(d.fields || {});
}

/** استعلام بشروط AND؛ كل شرط [حقل، عملية EQUAL|IN، قيمة]. */
async function firestoreQuery(accessToken, collection, conds, limit = 200) {
const val = v => Array.isArray(v) ? { arrayValue: { values: v.map(x => ({ stringValue: String(x) })) } } : { stringValue: String(v) };
const filters = conds.map(([f, op, v]) => ({ fieldFilter: { field: { fieldPath: f }, op, value: val(v) } }));
const where = filters.length === 1 ? filters[0] : { compositeFilter: { op: 'AND', filters } };
const resp = await fetch(`${FS_BASE}:runQuery`, {
method: 'POST',
headers: { 'Authorization': `Bearer ${accessToken}`, 'Content-Type': 'application/json' },
body: JSON.stringify({ structuredQuery: { from: [{ collectionId: collection }], where, limit } })
});
if (!resp.ok) throw new Error(`Firestore QUERY ${collection}: ${resp.status}`);
const arr = await resp.json();
return (Array.isArray(arr) ? arr : []).filter(r => r.document).map(r => decodeFields(r.document.fields || {}));
}

export { pushAudience, broadcastAudience, topicsFor };

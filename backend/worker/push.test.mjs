import assert from 'node:assert/strict';
import { pushAudience, broadcastAudience, topicsFor } from './worker.js';

const now = Date.now();
const msg = (o) => ({ senderId: 'u1', senderName: 'أبو خالد', text: 'مرحبا', timestamp: now, ...o });
const del = { uid: 'u1', role: 'delegate', camp: 'c1' };

// رسالة المخيم: طاقم المخيم + الإدارة
let a = pushAudience('camps/c1/messages/m1', msg({ threadId: 'c1' }), del);
assert.deepEqual(a.filters, [[['aud', 'EQUAL', 'staff_c1']], [['aud', 'EQUAL', 'admin']]]);
// مندوب لا يرسل باسم مخيم آخر
assert.equal(pushAudience('camps/c2/messages/m1', msg({}), del).error, 'forbidden');
// لا انتحال: المرسل في الرسالة غير صاحب الرمز
assert.equal(pushAudience('camps/c1/messages/m1', msg({ senderId: 'x' }), del).error, 'not_sender');
// رسالة قديمة لا تُعاد إشعاراً
assert.equal(pushAudience('camps/c1/messages/m1', msg({ timestamp: now - 3600e3 }), del).error, 'stale');
// الطاقم يكتب لمستفيد: يصل للمستفيد وحده
a = pushAudience('camps/c1/benMessages/m2', msg({ threadId: 'ben_b9' }), del);
assert.deepEqual(a.filters, [[['uid', 'EQUAL', 'b9']]]);
// المستفيد يكتب في محادثته فقط
const ben = { uid: 'b9', role: 'beneficiary', camp: 'c1' };
assert.equal(pushAudience('camps/c1/benMessages/m3', msg({ senderId: 'b9', threadId: 'ben_b9' }), ben).topic, 'grcs_staff_c1');
assert.equal(pushAudience('camps/c1/benMessages/m3', msg({ senderId: 'b9', threadId: 'ben_b8' }), ben).error, 'forbidden');
assert.equal(pushAudience('globalMessages/global/messages/m4', msg({ senderId: 'b9' }), ben).error, 'forbidden');
// البث: موضوع بنص عام
a = broadcastAudience('c1', del);
assert.equal(a.topic, 'grcs_ben_c1'); assert.equal(a.generic, true); assert.ok(!a.text.includes('مرحبا'));
assert.equal(broadcastAudience('c2', del).error, 'forbidden');
assert.deepEqual(topicsFor({ role: 'admin' }), ['grcs_admins_all', 'grcs_staff_all']);
assert.equal(pushAudience('users/x', msg({}), del).error, 'bad_path');
console.log('push audience: ok');

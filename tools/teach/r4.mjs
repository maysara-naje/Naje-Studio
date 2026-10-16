import { ask } from './h.mjs';
const qs=['عندي مقهى صغير بنابلس، اكتبلي 3 أفكار بوستات انستغرام لهالأسبوع','What is the difference between a CV and a resume? Keep it short.','شو أحسن وقت لنشر فيديو تيك توك؟','اكتبلي رسالة اعتذار لعميل تأخر طلبه يومين'];
for(const q of qs){ const r=await ask(q); console.log('### '+q+'\n'+r.slice(0,700)+'\n'); }

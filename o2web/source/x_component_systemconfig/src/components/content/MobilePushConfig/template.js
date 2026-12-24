// 预览用的示例消息, 可以在页面上修改或换成真实消息
const work = {
  id: '示例-待办', work: '示例-工作', processName: '报销审批', applicationName: '财务', activityName: '部门经理审批',
  creatorPerson: '李四@lisi@P', creatorUnitName: '市场部', startTime: '2026-12-24 09:30:00', priority: '高'
};
export const samples = {
  task_create: {person: '张三@zhangsan@P', title: '李四提交的差旅报销', body: work},
  meeting_invite: {person: '张三@zhangsan@P', title: '周例会', body: {id: '示例-会议', subject: '周例会', startTime: '2026-12-24 14:00:00', completedTime: '2026-12-24 15:00:00', applicant: '李四@lisi@P', invitePersonList: ['张三@zhangsan@P', '王五@wangwu@P']}},
  cms_publish: {person: '张三@zhangsan@P', title: '元旦放假通知', body: {id: '示例-文档', title: '元旦放假通知', categoryName: '公告', creatorPerson: '李四@lisi@P', publishTime: '2026-12-24 10:00:00'}},
  calendar_alarm: {person: '张三@zhangsan@P', title: '客户拜访', body: {title: '客户拜访', startTime: '2026-12-24 16:00:00', locationName: '客户公司'}}
};

export const fcmFields = ['channelId', 'sound', 'icon', 'color', 'tag', 'clickAction', 'ttl', 'collapseKey', 'badge', 'category', 'threadId'];

export const starters = {
  telegram: {
    json: JSON.stringify({
      method: 'sendMessage', parse_mode: 'HTML', text: '<b>{{title}}</b>\n{{body.processName}}',
      reply_markup: {inline_keyboard: [[{text: '打开', url: '{{mobileLink}}'}]]}
    }, null, 2),
    script: "const lines = ['<b>' + message.title + '</b>'];\nif (message.body.processName) lines.push(message.body.processName);\nreturn {\n  parse_mode: 'HTML',\n  text: lines.join('\\n')\n};"
  },
  fcm: {
    json: JSON.stringify({
      notification: {title: '{{body.processName}}', body: '{{title}}'}, data: {type: '{{type}}', id: '{{body.id}}'},
      android: {priority: 'HIGH'}, apns: {payload: {aps: {sound: 'default', badge: '{{1 | number}}'}}}
    }, null, 2),
    script: "return {\n  notification: {title: message.body.processName || 'O2OA', body: message.title},\n  data: {type: message.type, id: message.body.id || ''}\n};"
  }
};

const escapeHtml = (s)=>s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
const TAGS = ['b', 'strong', 'i', 'em', 'u', 'ins', 's', 'strike', 'del', 'code', 'pre', 'blockquote', 'a'];

// 只保留 Telegram 支持的标签, 去掉全部属性, 避免预览内容在页面上执行脚本
export function sanitize(text, parseMode) {
  if (String(parseMode).toUpperCase() !== 'HTML') return escapeHtml(text);
  const doc = new DOMParser().parseFromString(text, 'text/html');
  const walk = (node)=>Array.from(node.childNodes).map((n)=>{
    if (n.nodeType === 3) return escapeHtml(n.nodeValue);
    if (n.nodeType !== 1) return '';
    const tag = n.tagName.toLowerCase();
    if (tag === 'a') return `<u>${walk(n)}</u>`;
    return TAGS.includes(tag) ? `<${tag}>${walk(n)}</${tag}>` : walk(n);
  }).join('');
  return walk(doc.body);
}

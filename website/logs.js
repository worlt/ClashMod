'use strict';
// The capture service survives leaving its activity. Keep the simulated writer independent
// of the visible 128-row window, as in LogcatService and LogcatCache.
const records = [
  ['Info', '已加载示例配置，规则模式'], ['Info', '代理集合更新完成'],
  ['Info', '[TCP] browser.example:443 → 香港 03'], ['Info', '[DNS] media.example · 命中缓存'],
  ['Warning', '资源更新超时，继续使用本地副本'], ['Info', '[TCP] video.example:443 → 直连'],
  ['Info', '节点健康检查完成'], ['Info', '[TCP] news.example:443 → 香港 03']
];
const logTime = time => new Date(time).toLocaleTimeString('zh-CN', {hour12: false});
const logDate = time =>
    new Date(time).toLocaleDateString('zh-CN', {month: 'short', day: 'numeric'}) + ' ' + logTime(time);
const historyLogs = [0, 1].map((i) => {
  const started = Date.now() - (i ? 86400 : 1800) * 1000;
  return {
    started,
    items: records.slice(0, i ? 4 : 8)
               .map(([level, text], k) => ({id: k, time: started + k * 1600, level, text}))
  };
});
let capture = null, logView = '', openedLog = null, originTop = 0, logTimer;
function logShortcut() {
  return `<button class="icon log-shortcut ${
      capture ? 'busy' : ''}" data-do="logs" title="运行日志" aria-label="运行日志${
      capture ? '，正在抓取' : ''}">${icon('journal')}</button>`;
}
function logLine(entry) {
  return `<button class="log-entry" data-do="message:${
      entry.id}" title="长按模拟复制"><span class="row"><time>${
      logTime(entry.time)}</time><b class="level-${entry.level}">${entry.level}</b></span><span>${
      esc(entry.text)}</span></button>`;
}
function addRecord() {
  const i = capture.items.length;
  const [level, text] = online ? records[i % records.length] : ['Info', '等待核心启动'];
  if (!online && capture.items.at(-1)?.text === text) return;
  const entry = {id: i, time: Date.now(), level, text};
  capture.items.push(entry);
  if (logView !== 'live') return;
  const list = $('#entries');
  const pin = list.scrollTop < 4, was = list.scrollHeight;
  list.insertAdjacentHTML('afterbegin', logLine(entry));
  if (!pin) list.scrollTop += list.scrollHeight - was;
  if (list.children.length > 128) list.lastElementChild.remove();
  $('#liveCount').textContent = `${capture.items.length} 条`;
}
function openLogs() {
  $('#toast').textContent = '';
  if (dialog.open) dialog.close();
  if (!logView) originTop = main.scrollTop;
  logView = capture ? 'live' : openedLog ? 'file' : 'list';
  const live = logView === 'live', file = logView === 'file';
  $('#app').classList.add('reading-logs');
  $('header').innerHTML = ib('logBack', 'back', '返回') +
      `<h1 class="fill">${
                              live     ? '实时日志' :
                                  file ? '历史日志' :
                                         '运行日志'}</h1>` +
      (file     ? ib('logExport', 'up', '导出日志') + ib('deleteLog', 'trash', '删除此日志') :
           live ? '' :
           historyLogs.length ? ib('clearLogs', 'trash', '删除所有日志') :
                                '');
  main.scrollTop = 0;
  if (!file && !live) {
    main.innerHTML = `<section class="card capture-intro"><span class="badge">${
        icon(
            'journal')}</span><h2>日志捕捉工具</h2><p>开始后，离开页面也会继续抓取。<br>请在排查结束时停止。</p>${
        button('capture', '开始抓取')}</section>
   <div class="row between history-heading"><h3>历史记录</h3><small>${historyLogs.length} 份</small></div>
   ${
        historyLogs.length ? `<div class="card log-files">${
                                 historyLogs
                                     .map(
                                         (item, i) => badgeLine(
                                             'logEntry:' + i, 'file', logDate(item.started),
                                             item.items.length + ' 条 · clash-' + item.started + '.log'))
                                     .join('')}</div>` :
                             '<p class="empty">暂无历史日志</p>'}
   <small class="log-tip">此处使用模拟日志，刷新页面后重置。正式版写入应用缓存，分享前请检查域名和地址。</small>`;
    return;
  }
  const session = capture || openedLog;
  const visible = live ? session.items.slice(-128).reverse() : session.items;
  main.innerHTML =
      `<section class="card log-status row"><div class="fill"><b class="${live ? 'status' : ''}">${
          live ? '正在抓取' : logDate(session.started)}</b><small><span id="liveCount">${
          session.items.length} 条</span> · ${live ? '最近 128 条可见' : '按时间顺序'}</small></div>${
          live ? `<button class="stop" data-do="stopCapture"><i></i>停止抓取</button>` : ''}</section>
 <div class="card" id="entries" aria-label="${live ? '实时' : '历史'}日志内容">${
          visible.map(logLine).join('')}</div><small class="log-tip">${
          live ? '返回后继续抓取，停止后可导出。' : '点击查看一条消息，长按模拟复制。'} · 模拟数据</small>`;
}
function logAction(raw) {
  const [a, k] = raw.split(':');
  switch (a) {
    case 'logs':
      openLogs();
      break;
    case 'logBack':
      if (openedLog) {
        openedLog = null;
        openLogs();
        break
      }
      logView = '';
      $('#app').classList.remove('reading-logs');
      render();
      main.scrollTop = originTop;
      break;
    case 'capture':
      if (capture) break;
      capture = {started: Date.now(), items: []};
      addRecord();
      openLogs();
      logTimer = setInterval(addRecord, 1500);
      break;
    case 'stopCapture':
      if (!capture) break;
      clearInterval(logTimer);
      historyLogs.unshift(capture);
      capture = null;
      openLogs();
      notify('已停止，示例记录已加入历史');
      break;
    case 'logEntry':
      openedLog = historyLogs[Number(k)];
      openLogs();
      break;
    case 'message': {
      const msg = (capture || openedLog).items[Number(k)];
      if (!msg) break;
      sheet(
          '日志详情',
          `<small>${logTime(msg.time)} · ${msg.level}</small>${note(esc(msg.text))}` +
              button('copyMessage', '模拟复制消息'));
      break;
    }
    case 'copyMessage':
      dialog.close();
      notify('已模拟复制，未访问剪贴板');
      break;
    case 'logExport': {
      const text = [
        '# Capture on ' + logDate(openedLog.started),
        ...openedLog.items.map(x => `${logTime(x.time).padStart(12)} ${x.level.padStart(7)}: ${x.text}`)
      ].join('\n');
      sheet(
          '导出日志',
          `<small>clash-${openedLog.started}.log · 纯文本</small><pre class="log-export">${
              esc(text)}</pre>` +
              note('正式版通过系统文件选择器导出。日志正文可能包含敏感信息，分享前请检查。') +
              button('exportLogDemo', '模拟保存'));
      break;
    }
    case 'exportLogDemo':
      dialog.close();
      notify('已演示保存，未写入文件');
      break;
    case 'clearLogs':
      popup('删除所有日志', '<p>所有历史日志将丢失。</p>' + button('clearDone', '删除'));
      break;
    case 'clearDone':
    case 'deleteLog':
      if (capture) break;
      if (a === 'clearDone')
        historyLogs.length = 0;
      else if (historyLogs.includes(openedLog))
        historyLogs.splice(historyLogs.indexOf(openedLog), 1);
      else
        break;
      openedLog = null;
      dialog.close();
      openLogs();
      break;
    default:
      return false;
  }
  return true;
}
let pressTimer, heldLog;
document.addEventListener('pointerdown', e => {
  const row = e.target.closest('.log-entry');
  heldLog = null;
  if (row)
    pressTimer = setTimeout(() => {
      heldLog = row;
      logAction('copyMessage')
    }, 550);
});
for (const event of ['pointerup', 'pointercancel', 'pointermove'])
  document.addEventListener(event, () => clearTimeout(pressTimer));
document.addEventListener('click', e => {
  if (heldLog?.contains(e.target)) e.stopImmediatePropagation()
}, true);
document.addEventListener('keydown', e => {
  if (e.key === 'Escape' && !dialog.open && logView) logAction('logBack')
});

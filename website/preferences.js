'use strict';
const demoApps = [
  ['示例浏览器', 'example.browser', 2, 3], ['示例视频', 'example.video', 3, 1],
  ['示例音乐', 'example.audio', 1, 4], ['示例系统应用', 'example.system', 4, 2, true]
];
let appQuery = '', appInitial = null, packageBuffer = ['example.browser'], reminderSeen = false;
const packages = () => demoApps.filter((_, i) => prefs['app' + i]).map(a => a[1]);
function finishApps() {
  if (appInitial !== null && online && appInitial !== packages().join('\n')) {
    resetSession();
    notify('名单已更改，已模拟重启服务');
  }
  appInitial = null;
  appQuery = '';
}
function appRows() {
  const by = prefs.appSort || 0;
  return demoApps.map((item, i) => ({item, i}))
             .filter(({item}) => !item[4] || prefs.systemApps)
             .filter(
                 ({item}) =>
                     item.slice(0, 2).some(s => s.toLowerCase().includes(appQuery.trim().toLowerCase())))
             .sort(
                 (a, b) => Number(!!prefs['app' + b.i]) - Number(!!prefs['app' + a.i]) ||
                     (prefs.reverse ? -1 : 1) *
                         (by < 2 ? a.item[by].localeCompare(b.item[by], 'zh-CN') : a.item[by] - b.item[by]))
             .map(
                 ({item, i}) => switchRow('app' + i, `${item[0]}<small class="package">${item[1]}</small>`))
             .join('') ||
      '<p class="empty">没有符合条件的应用</p>';
}
function apps() {
  appInitial ??= packages().join('\n');
  sheet(
      '分应用代理',
      selector('access_control_mode', '访问控制模式', online || !prefs.route_system_traffic) +
          note(online ? '更改名单后退出，服务会重启。模式需断开后修改。' : '名单只在所选应用模式下生效。') +
          `<input type="search" id="appQuery" placeholder="搜索应用名称或包名" aria-label="搜索应用名称或包名" value="${
              esc(appQuery)}">
 <div class="row between sm"><button data-do="batch:0">全选</button><button data-do="batch:1">全不选</button><button data-do="batch:2">反选</button>${
              ib('appsMore', 'more', '列表选项')}</div>
 <div id="appRows">${appRows()}</div>` +
          note('仅含虚构应用。批量操作只影响搜索结果，保留被筛选隐藏的选择。'));
}
function appOptions() {
  sheet(
      '列表选项',
      selector('appSort', '排序依据') + switchRow('reverse', '反序') +
          switchRow('systemApps', '显示系统应用') + line('batch:3', 'down', '从剪贴板导入') +
          line('batch:4', 'up', '导出到剪贴板') + line('apps', 'refresh', '重新加载列表') +
          note('已选应用优先。仅模拟剪贴板，导入匹配当前已加载的应用；未匹配时保留原选择。') +
          `<pre class="log-export">${packageBuffer.join('\n') || '模拟剪贴板为空'}</pre>`,
      'apps');
}
function batchApps(i) {
  const loaded = demoApps.map((app, j) => ({app, j})).filter(({app}) => !app[4] || prefs.systemApps);
  if (i === 4) {
    packageBuffer = loaded.filter(({j}) => prefs['app' + j]).map(({app}) => app[1]);
    appOptions();
    return;
  }
  const targets = i === 3 ? loaded : loaded.filter(({app}) =>
      app.slice(0, 2).some(value => value.toLowerCase().includes(appQuery.trim().toLowerCase())));
  if (i === 3 && !targets.some(({app}) => packageBuffer.includes(app[1]))) {
    notify('剪贴板没有匹配到当前已加载的应用，原选择未更改。');
    return;
  }
  targets.forEach(({app, j}) => {
    prefs['app' + j] = i === 0 || i === 2 && !prefs['app' + j] || i === 3 && packageBuffer.includes(app[1]);
  });
  apps();
}
document.addEventListener('input', ({target}) => {
  if (target.id === 'appQuery') {
    appQuery = target.value;
    $('#appRows').innerHTML = appRows()
  }
});
const exampleFields = {
  authentication: ['示例认证 A', '示例认证 B'],
  secret: ['示例值 A', '示例值 B'],
  hosts: [['demo.example', '192.0.2.1'], ['media.example', '192.0.2.2']],
  name_server_policy: [['demo.example', '192.0.2.1'], ['media.example', '192.0.2.2']],
  geoip_fallback_code: ['CN', 'US'],
  bind_address: ['127.0.0.1', '::1'],
  allow_origins: ['https://demo.example', 'https://media.example']
};
const fileDemos = {
  import_geoip_file: 'GeoIP.dat',
  import_geosite_file: 'GeoSite.dat',
  import_country_file: 'Country.mmdb',
  import_asn_file: 'ASN.mmdb'
};
// EditableText, EditableTextList and EditableTextMap use distinct empty and reset states.
let fieldValues = [];
function fieldSummary(id) {
  const value = advanced[id], {kind, empty} = controlFor(id);
  if (value === undefined) return '不修改';
  if (Array.isArray(value)) return value.length ? `${value.length} 项` : '空';
  if (!value || (kind === 'port' && value < 0)) return empty;
  return id === 'controller.secret' ? '已设置' : `<span class="field-summary">${esc(String(value))}</span>`;
}
function fieldInput(id, value, label) {
  return `<label>${label}<input id="${id}" autocomplete="off" spellcheck="false" value="${
      esc(String(value))}"></label>`;
}
function drawField(id, title, back, refresh) {
  const key = id.split('.')[1], {kind, empty} = controlFor(id);
  const map = kind === 'editableTextMap', multi = map || kind === 'editableTextList';
  const sensitive = key === 'secret' || key === 'authentication';
  if (!refresh) fieldValues = multi ? [...(advanced[id] ?? [])] : [advanced[id] ?? ''];
  const label = x => map ? x.join(' → ') : x;
  const chips =
      valuesFor(key).map((v, i) => `<button data-do="field:${id}:${i}">${esc(label(v))}</button>`).join('');
  const rows = (multi ? fieldValues : [])
                   .map(
                       (v, i) => `<div class="row field-item"><span class="fill">${esc(label(v))}</span>${
                           ib('dropField:' + id + ':' + i, 'trash', '移除第 ' + (i + 1) + ' 项')}</div>`)
                   .join('');
  let form = '';
  if (multi) {
    form = rows || '<p class="muted">暂无条目</p>';
    if (!sensitive)
      form +=
          (map ? fieldInput('entryKey', '', '域名（键）') : '') +
          fieldInput(
              'entryValue', '', map ? (key === 'hosts' ? '地址（值）' : '域名服务器（值）') : '新条目') +
          line('appendField:' + id, 'plus', '添加条目');
  } else if (!sensitive) {
    const v = fieldValues[0];
    form = fieldInput('entryValue', kind === 'port' && v <= 0 ? '' : v, title);
  } else
    form = `<p>${esc(fieldValues[0] || '未填写')}</p>` + line('clearSecret', '', '清空');
  const hint = multi ?
      (map ? '同名键以最后一项为准。移除全部后保存会写入空映射。' : '移除全部后保存会写入空列表。') :
      `留空保存表示「${empty}」。`;
  (multi ? sheet : popup)(
      title,
      form + '<small class="bad" id="fieldError" role="alert"></small>' +
          `<div class="field-samples"><small>示例</small>${chips}</div>` +
          button('saveField:' + id, '保存') + line('resetField:' + id, 'refresh', '重置为不修改') +
          note(hint + '重置后沿用配置。' + (sensitive ? '仅可选用虚构示例。' : '请只填写示例数据。')),
      back);
}
function appendField() {
  const input = $('#entryValue'), k = $('#entryKey');
  if (!input.value.trim() || (k && !k.value.trim())) {
    $('#fieldError').textContent = k ? '键和值都需要填写' : '请填写条目';
    return false;
  }
  fieldValues.push(k ? [k.value.trim(), input.value.trim()] : input.value);
  return true;
}
function saveField(id) {
  const {kind} = controlFor(id), input = $('#entryValue');
  if (kind === 'editableTextMap' || kind === 'editableTextList') {
    if ((input?.value || $('#entryKey')?.value) && !appendField()) return false;
    advanced[id] = kind === 'editableTextMap' ? [...new Map(fieldValues)] : [...fieldValues];
  } else if (kind === 'port') {
    // NullableTextAdapter.Port maps an empty or invalid Int to zero, not null.
    const n = Number(input.value);
    advanced[id] = /^[+-]?\d+$/.test(input.value) && n >= -2147483648 && n <= 2147483647 ? n : 0;
  } else
    advanced[id] = input?.value ?? fieldValues[0];
  return true;
}
function valuesFor(key) {
  if (exampleFields[key]) return exampleFields[key];
  if (key.endsWith('_port')) return ['7890', '7891'];
  if (key.endsWith('_ports')) return ['80', '443', '8000-8080'];
  if (/listen|controller/.test(key)) return ['127.0.0.1:9000', '127.0.0.1:9001'];
  if (/server|^fallback$/.test(key)) return ['192.0.2.1', '192.0.2.2'];
  if (/ipcidr|address/.test(key)) return ['192.0.2.0/24', '198.51.100.0/24'];
  return ['demo.example', 'media.example'];
}
function advancedSample(id, refresh = false) {
  const [group, key] = id.split('.'), title = labels[key] || cmod.groups[sections[group][1]][key];
  const back = 'advanced:' + group;
  if (group === 'age') {
    sheet(
        title,
        note('仅演示操作，不接收、生成或复制真实密钥。') +
            line('keyDemo:pair:' + id, 'bolt', '生成密钥对') +
            line('keyDemo:public:' + id, 'file', '从示例私钥生成公钥'),
        back);
    return
  }
  if (fileDemos[key]) {
    sheet(
        title,
        note('支持 .metadb、.db、.dat 和 .mmdb。这里只模拟文件选择，不改动数据库。') +
            line('geoDemo:' + key, 'file', fileDemos[key]) + line('geoDemo:bad', 'file', '无效示例.txt'),
        back);
    return
  }
  drawField(id, title, back, refresh);
}
function prefAction(raw) {
  const [a, id, arg] = raw.split(':'), [group, key] = (id || '').split('.');
  switch (a) {
    case 'field': {
      const v = valuesFor(key)[Number(arg)];
      if (['editableTextMap', 'editableTextList'].includes(controlFor(id).kind))
        fieldValues.push(v);
      else
        fieldValues = [v];
      advancedSample(id, true);
      break;
    }
    case 'clearSecret':
      fieldValues = [''];
      advancedSample('controller.secret', true);
      break;
    case 'appendField':
      if (appendField()) advancedSample(id, true);
      break;
    case 'dropField':
      fieldValues.splice(Number(arg), 1);
      advancedSample(id, true);
      break;
    case 'saveField':
      if (saveField(id)) advancedPage(group);
      break;
    case 'resetField':
      delete advanced[id];
      advancedPage(group);
      break;
    case 'geoDemo':
      if (id === 'bad') {
        dialog.querySelector('.note').textContent = '文件格式不支持，请重新选择。';
        break
      }
      prefs[id] = true;
      advancedPage('geo');
      break;
    case 'keyDemo':
      sheet(
          '示例结果',
          note('以下仅为占位文字。') + line('keyCopy', 'file', '公钥 · 示例') +
              (id === 'pair' ? line('keyCopy', 'shield', '私钥 · 示例') : '') +
              '<small id="copyStatus"></small>',
          'sample:' + arg);
      break;
    case 'keyCopy':
      $('#copyStatus').textContent = '已模拟复制，未访问剪贴板';
      break;
    case 'reminder':
      if (!prefs.cmfa_reminders || reminderSeen) {
        sheet(
            'CMFA 更新提醒', note('已关闭提醒或已确认这个示例版本。重新打开提醒开关可再次演示。'), 'scene');
        break
      }
      reminderSeen = true;
      sheet(
          'CMFA 更新提醒',
          note('上游 CMFA 有新版本（虚构示例）。当前基准为 2.11.37。') + button('close', '知道了') +
              line('muteReminder', '', '不再提醒'));
      break;
    case 'muteReminder':
      prefs.cmfa_reminders = false;
      reminderSeen = false;
      dialog.close();
      break;
    default:
      return false;
  }
  return true;
}

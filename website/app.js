'use strict';
document.body.classList.toggle('tablet-preview', new URLSearchParams(location.search).get('device') === 'tablet');
const $ = s => document.querySelector(s);
const main = $('main'), dialog = $('dialog');
const paths = {
  journal: 'M4 4a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2ZM8 8h8m-8 4h8m-8 4h4',
  trash: 'M3 6h18M9 6V3h6v3m-10 0 1 14q0 1 1 1h10q1 0 1-1l1-14M10 10v7m4-7v7',
  home: 'M3 10 12 3l9 7v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1Z',
  proxy:
      'M6 16 10.5 8m3 0L18 16M8 19h8M9 5a3 3 0 1 0 6 0 3 3 0 1 0-6 0M2 19a3 3 0 1 0 6 0 3 3 0 1 0-6 0m14 0a3 3 0 1 0 6 0 3 3 0 1 0-6 0',
  file: 'M6 3h8l5 5v12a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1ZM14 3v6h5M9 12h6m-6 4h5',
  settings:
      'M9 4l1-2h4l1 2 2 1 2-.2 2 3.5-1.4 1.8v3.8l1.4 1.8-2 3.5-2-.2-2 1-1 2h-4l-1-2-2-1-2 .2-2-3.5 1.4-1.8v-3.8L3 8.3l2-3.5L7 5Zm-.5 8a3.5 3.5 0 1 0 7 0 3.5 3.5 0 1 0-7 0',
  plus: 'M12 4v16M4 12h16',
  close: 'M6 6l12 12M6 18 18 6',
  right: 'm9 6 6 6-6 6',
  check: 'm4 12 5 5L20 6',
  power: 'M12 2v10m-6-7a9 9 0 1 0 12 0',
  up: 'M12 20V4m-7 7 7-7 7 7',
  down: 'M12 4v16m-7-7 7 7 7-7',
  refresh: 'M20 10a8.2 8.2 0 1 0-.6 6M20 4v6h-6',
  more:
      'M11.5 5a.5.5 0 1 0 1 0 .5.5 0 1 0-1 0m0 7a.5.5 0 1 0 1 0 .5.5 0 1 0-1 0m0 7a.5.5 0 1 0 1 0 .5.5 0 1 0-1 0',
  moon: 'M20 15a9 9 0 0 1-11-12 9.4 9.4 0 1 0 11 12Z',
  bolt: 'M14 2 4 14h7l-1 8 10-12h-7Z',
  link: 'M10 13a5 5 0 0 0 7 0l3-3a5 5 0 0 0-7-7l-2 2m3 6a5 5 0 0 0-7 0l-3 3a5 5 0 0 0 7 7l2-2',
  scan: 'M3 8V4h4m10 0h4v4M3 16v4h4m10 0h4v-4M3 12h18M8 8h2m4 0h2m-8 8h2m4 0h2',
  search: 'M3 10a7 7 0 1 0 14 0 7 7 0 1 0-14 0m12 5 6 6',
  star: 'M12 2l3 6.4 7 1-5 5 1.1 7L12 18l-6.1 3.4 1.1-7-5-5 7-1Z',
  box: 'M3 4h18v5H3Zm1 5v11h16V9m-10 4h4',
  globe: 'M2 12a10 10 0 1 0 20 0 10 10 0 1 0-20 0m0 0h20M12 2c-6 5-6 15 0 20 6-5 6-15 0-20Z',
  locate:
      'M4 12a8 8 0 1 0 16 0 8 8 0 1 0-16 0M12 1v5m0 12v5M1 12h5m12 0h5M10 12a2 2 0 1 0 4 0 2 2 0 1 0-4 0',
  list: 'M4 6h16M4 12h16M4 18h16',
  sort: 'M3 6h17M3 12h12M3 18h7',
  help: 'M2 12a10 10 0 1 0 20 0 10 10 0 1 0-20 0m7-3a3 3 0 1 1 4 3q-1 .5-1 2m0 3v.2',
  shield: 'M12 2 4 5v6q0 7 8 11 8-4 8-11V5ZM9 12l2 2 4-5',
  back: 'm14 6-6 6 6 6'
};
const icon = name =>
    `<svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.85" stroke-linecap="round" stroke-linejoin="round"><path d="${
        paths[name]}"/></svg>`;
const ib = (a, i, t) =>
    `<button class="icon" data-do="${a}" aria-label="${t}" title="${t}">${icon(i)}</button>`;
const line = (a, i, t, tail = icon('right')) => `<button class="line" data-do="${a}">${
    i ? icon(i) : ''}<span class="fill truncate">${t}</span>${tail}</button>`;
const tabs = (key, items, idx, cls = 'segment') => `<div class="${cls}">${
    items.map((t, i) => `<button data-do="${key}:${i}" aria-pressed="${i === idx}">${t}</button>`)
        .join('')}</div>`;
const esc = s =>
    s.replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;').replaceAll('"', '&quot;');
const modes = ['规则', '全局', '直连'], pages = ['首页', '代理', '配置', '设置'];
const nodes = [
  '香港 01', '香港 02', '香港 03', '日本 01', '日本 02', '新加坡 01', '新加坡 02', '美国 01', '美国 02',
  '德国 01', '英国 01', '韩国 01'
].map((name, i) => ({
        name,
        id: i,
        type: ['SS', 'Trojan', 'VMess'][i % 3],
        ms: [42, 56, 38, 65, 77, 83, 89, 168, 211, 256, 239, 72][i],
        fav: i === 2 || i === 5
      }));
const demoProfiles = () =>
    [{
      uid: 'base0',
      source: sources[0],
      name: '主力订阅',
      usage: 65,
      total: 100,
      days: 18,
      age: '2 分钟前更新'
    },
     {
       uid: 'base1',
       source: sources[2],
       name: '备用订阅',
       usage: 36,
       total: 200,
       days: 32,
       age: '1 小时前更新'
     },
     {uid: 'base2', type: 'file', name: '本地配置', age: '本地文件'}];
let profiles = demoProfiles(), profile = 0, page = 0, mode = 0, selected = 2, recent = [2, 3, 0],
    online = true, start = Date.now() - 9378000;
let filter = 0, query = '', section = 0, testing = false;
const scroll = pages.map(() => 0), flags = {
  dark: themeMedia.matches,
  web: true,
  traffic: true,
  auto: false
};
let order = ['summary', 'traffic', 'web'];
const sites = ['Google', 'GitHub', 'YouTube', 'Apple'].map(
    (name, i) => ({
      name,
      mark: name.toLowerCase(),
      host: ['www.google.com', 'github.com', 'www.youtube.com', 'www.apple.com'][i],
      ms: null,
      base: [82, 126, 98, 32][i]
    }));
let toastTimer;
function notify(text) {
  clearTimeout(toastTimer);
  $('#toast').textContent = text;
  toastTimer = setTimeout(() => $('#toast').textContent = '', 2000)
}
function sheet(title, body, back = '') {
  dialog.classList.remove('reader', 'popup');
  dialog.dataset.back = back;
  dialog.innerHTML = `<div class="top"><button class="grip" aria-label="收起" data-do="close"></button><div class="row">${
      back ? ib(back, 'back', '返回') : ''}<h2 id="sheet-title" class="fill">${title}</h2></div></div>${body}`;
  if (!dialog.open) dialog.showModal();
  dialog.scrollTop = 0;
}
function popup(title, body, back = 'close', cancel = '取消') {
  dialog.classList.remove('reader');
  dialog.classList.add('popup');
  dialog.dataset.back = back;
  dialog.innerHTML = `<h2 id="sheet-title">${title}</h2><div class="popup-body">${body}</div>
      <div class="popup-actions"><button data-do="${back}">${cancel}</button></div>`;
  const actions = dialog.querySelector('.popup-actions');
  const primary = dialog.querySelector('.popup-body > .primary');
  if (primary) {
    primary.classList.remove('primary', 'wide');
    if (/^(confirm:|discard:|clearDone|resetOverrides)/.test(primary.dataset.do)) primary.classList.add('danger');
    actions.append(primary);
  }
  if (!dialog.open) dialog.showModal();
  (dialog.querySelector('input') || actions.firstElementChild).focus({preventScroll:true});
  dialog.scrollTop = 0;
}
const button = (a, t) => `<button class="primary wide" data-do="${a}">${t}</button>`;
function clock() {
  let n = Math.floor((Date.now() - start) / 1000);
  return [Math.floor(n / 3600), Math.floor(n / 60) % 60, n % 60]
      .map(v => String(v).padStart(2, '0'))
      .join(':')
}
function rate(ms) {
  return `<span class="${ms > 180 ? 'warn' : 'good'} sm">${ms} ms</span>`
}
function meter(p) {
  return `<span class="meter"><i style="width:${100 * p.usage / p.total}%"></i></span>`
}
function summary() {
  const n = nodes[selected], p = profiles[profile];
  return `<section class="card summary">${
      mode === 2 ? line('choose', 'globe', '直连模式 · 不使用代理') :
                   `<button class="line" data-do="choose"><span class="badge">${
                       icon('proxy')}</span><span class="fill"><small>当前代理</small><b>${
                       n.name}</b></span>${online ? rate(n.ms) : ''}${icon('right')}</button>`}
  <button class="line" data-do="profiles"><span class="badge">${
      icon('file')}</span><span class="fill truncate"><small>当前配置</small><b>${
      esc(p.name)}</b></span><small>${p.total ? `剩余 ${p.days} 天` : p.age}</small>${
      icon('right')}</button>
  ${p.total ? `<div class="quota">${meter(p)}${p.usage} / ${p.total} GB</div>` : ''}</section>`;
}
const samples = [
  25, 32, 29, 48, 44, 40, 49, 64, 51, 48, 57, 38, 40, 28, 52, 47, 63, 79, 59, 74, 51, 57, 45, 29, 36, 34,
  52, 72, 55, 81, 66, 58, 62, 85, 72, 64, 51, 57, 41, 48, 50, 68, 59, 57, 69, 83, 74, 88, 70, 66, 72
];
function plot() {
  const wave = (name, values) => {
    const d = values.map((v, i) => `${i ? 'L' : 'M'}${i * 7} ${100 - v}`).join(' ');
    return `<g style="color:var(--${name})"><defs><linearGradient id="${
        name}" x2="0" y2="1"><stop stop-color="currentColor" stop-opacity=".2"/><stop offset="1" stop-color="currentColor" stop-opacity=".01"/></linearGradient></defs><path d="${
        d}V100H0Z" fill="url(#${name})"/><path d="${
        d}" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" fill="none" vector-effect="non-scaling-stroke"/></g>`
  };
  return wave('down', samples) + wave('up', samples.map((_, i) => samples[(i + 7) % samples.length] * .42));
}
function traffic() {
  return `<section class="card traffic"><div class="numbers"><div class="speed accent">${
      icon('up')}<b id="upload">128</b><small>KB/s</small></div><div class="speed good">${
      icon(
          'down')}<b id="download">3.6</b><small>MB/s</small></div></div><svg class="chart" viewBox="0 0 350 100" preserveAspectRatio="none" aria-label="模拟流量曲线">${
      plot()}</svg><div class="foot"><span>${icon('up')}328 MB</span><span>${
      icon('down')}2.6 GB</span><button data-do="connections">128 个连接${
      icon('right')}</button></div></section>`
}
function mark(s) {
  return `<span class="mark">${
      s.mark ? `<img alt="" class="${['github', 'apple'].includes(s.mark) ? 'mono' : ''}" src="assets/${
                   s.mark}.svg">` :
               icon('globe')}</span>`
}
function siteResult(s) {
  return s.busy     ? '<small>测试中</small>' :
      s.ms === null ? '<small>—</small>' :
      s.ms < 0      ? '<small class="bad">超时</small>' :
                      rate(s.ms)
}
function web() {
  return `<section class="card web"><div class="row"><h3 class="fill">网站测试</h3>${
      ib('test', 'refresh', '测试全部网站')}${ib('sites', 'more', '管理测试网站')}</div><div class="sites ${
      sites.length ? '' : 'no-sites'}">${
      sites
          .map(
              (s, i) => `<button data-do="test:${i}" title="点击测试，长按编辑">${
                  mark(s)}<span class="truncate">${esc(s.name)}</span><span aria-live="polite">${
                  siteResult(s)}</span></button>`)
          .join('') ||
      button('site', '添加网站')}</div></section>`
}
function home() {
  if (!profiles.length)
    return `<div class="welcome"><img src="assets/cat.png" alt=""><h2>欢迎使用 ClashMod</h2><p>添加配置以开始使用</p>${
        button('add', '＋ 添加订阅')}<button class="accent" data-do="import:3">从备份恢复</button></div>`;
  if (!profiles[profile])
    return `<div class="welcome"><h2>尚未选择配置</h2><p>已保存 ${profiles.length} 个配置</p>${
        button('profiles', '选择配置')}</div>`;
  const cards = {summary, traffic, web};
  return `<section class="card hero ${online ? '' : 'off'}"><button data-do="power" aria-label="${
             online ? '断开连接' : '启动连接'}" class="power">${icon('power')}</button><b class="status">${
             online ? '已连接' : '未连接'}</b><time>${online ? clock() : '点击开关连接'}</time>${
             online ? tabs('mode', modes, mode) : '<span class="offline-space"></span>'}</section>` +
      order.map(k => k === 'summary' || (flags[k] && (online || k !== 'traffic')) ? cards[k]() : '')
          .join('');
}
// Only Selector groups accept manual picks. The group names and nodes are fixtures.
const fixtures = [
  {name: '代理选择', ids: nodes.map(n => n.id), initial: 2},
  {name: '流媒体', ids: [0, 1, 3, 4, 6, 7], initial: 3},
  {name: '自动选择', ids: [0, 2, 4, 5], automatic: true, initial: 2},
  {name: 'GLOBAL', ids: nodes.map(n => n.id), initial: 0}
];
const groupNames = () => mode === 2 ?
    [] :
    fixtures.filter(g => (!g.automatic || !prefs.exclude) && (mode === 1 || g.name !== 'GLOBAL'))
        .sort((a, b) => Number(b.name === 'GLOBAL') - Number(a.name === 'GLOBAL'));
const mainGroup = () => mode === 1 ? fixtures[3] : fixtures[0];
function activeGroup() {
  return groupNames().find(g => g.name === prefs.lastGroup) || groupNames()[0]
}
const choices = new Map();
const choiceKey = g => profiles[profile]?.uid + ':' + g.name;
function currentChoice(g) {
  return g.automatic ? g.ids.reduce((a, b) => nodes[a].ms <= nodes[b].ms ? a : b) :
                       choices.get(choiceKey(g)) ?? g.initial
}
function inheritedMode() {
  return [0, 2, 1, 0][advanced['general.mode'] || 0]
}
function changeMode(value) {
  mode = value;
  selected = currentChoice(mainGroup());
  clearResults()
}
function resetSession() {
  prefs.inherit = true;
  changeMode(inheritedMode());
  start = Date.now();
}
function nodeList() {
  const g = activeGroup(), picked = currentChoice(g);
  let list = (filter === 2 ? recent.map(i => nodes[i]) : nodes)
                 .filter(
                     n => (filter !== 1 || n.fav) && g.ids.includes(n.id) &&
                         `${n.name} ${n.type}`.toLowerCase().includes(query.trim().toLowerCase()));
  if (sortMode === 1) list.sort((a, b) => a.name.localeCompare(b.name, 'zh-CN'));
  if (sortMode === 2) list.sort((a, b) => a.ms - b.ms);
  return (g.automatic ? note('此组自动选择节点，不能手动切换。') : '') +
      `<div class="row sm muted"><span class="fill">${list.length} 个节点</span><button data-do="sort">${
             icon('sort')}${['默认排序', '名称排序', '延迟排序'][sortMode]}</button>${
             ib('locate', 'locate', '定位当前节点')}</div><div class="nodes cols${colCount}">${
             list.map(
                     n => `<div class="card node ${picked === n.id ? 'chosen' : ''}"><button class="pick" ${
                         g.automatic ? 'disabled' : ''} aria-pressed="${picked === n.id}" data-do="pick:${
                         n.id}"><strong class="truncate">${n.name}</strong><span class="row sm muted">${
                         picked === n.id ? icon('check') : ''}${n.type}<span class="end">${
                         testing ? '…' :
                                   rate(n.ms)}</span></span></button><button class="icon" data-do="fav:${
                         n.id}" aria-label="收藏 ${n.name}" aria-pressed="${n.fav}">${
                         icon('star')}</button></div>`)
                 .join('')}</div>${list.length ? '' : '<p class="empty">没有符合条件的节点</p>'}`;
}
function proxy() {
  return !online || !profiles[profile] ?
      `<div class="welcome proxy-offline"><h2>服务未启动</h2><p>${profiles[profile] ? '连接后可切换代理组和节点。' : '先选择一个已保存的配置，再启动服务。'}</p>${
          button(profiles[profile] ? 'power' : 'profiles', profiles[profile] ? '启动服务' : '选择配置')}</div>` :
      mode === 2 ?
      `<div class="welcome"><h2>直连模式</h2><p>当前不使用代理组。</p>${
          button('mode:0', '切换到规则模式')}</div>` :
      `<div class="search">${
          icon(
              'search')}<input id="query" type="search" aria-label="搜索节点" placeholder="搜索节点或协议" value="${
          esc(query)}"></div>${tabs('filter', ['全部', '收藏', '最近使用'], filter)}${
          tabs(
              'group', groupNames().map(g => g.name), groupNames().indexOf(activeGroup()),
              'strip')}<div id="nodeList">${nodeList()}</div>`
}
function config() {
  const content = [
    () =>
        profiles
            .map(
                (p, i) => `<section class="card profile ${
                    i === profile ?
                        'chosen' :
                        ''}"><div class="row"><button class="line" data-do="use:${i}"><span class="badge">${
                    icon(i === profile ? 'check' : 'file')}</span><b class="truncate">${esc(p.name)}</b>${
                    i === profile ? '<small class="accent">使用中</small>' :
                                    ''}</button>${ib('profile:' + i, 'more', '管理' + esc(p.name))}</div>${
                    p.total ? `${meter(p)}<div class="row between sub"><span>${p.usage} / ${
                                  p.total} GB</span>剩余 ${p.days} 天</div>` :
                              ''}<small>${p.age}</small></section>`)
            .join(''),
    () => details([
      ['DOMAIN-SUFFIX, example.com', '代理选择'], ['GEOSITE, cn', '直连'], ['GEOIP, CN', '直连'],
      ['MATCH', '默认代理']
    ]),
    () => `<div class="card">${overrides()}</div>`, resources
  ];
  return tabs('section', ['订阅', '规则', '覆写', '资源'], section) +
      (!profiles.length ? `<section class="card config-empty"><span class="badge">${icon('file')}</span><h2>还没有配置</h2><p>添加订阅、本地配置文件，或从备份恢复已有配置。</p>${button('add', '添加订阅')}${line('import:3', 'box', '从文件恢复')}</section>` : content[section]());
}
function details(rows) {
  return `<div class="card">${
      rows.map(([a, b]) => `<div class="kv row between"><span>${a}</span><small>${b}</small></div>`)
          .join('')}</div>`
}
function render() {
  if (logView) return;
  const top = main.scrollTop, left = $('.strip')?.scrollLeft || 0;
  $('header').innerHTML =
      `<h1 class="fill">${page ? pages[page] : '<img src="assets/cat.png" alt="">ClashMod'}</h1>` + [
        logShortcut() + ib('add', 'plus', '添加订阅'),
        profiles.length ? !online ? '' :
                                    (mode === 2 ? '' : ib('speed', 'bolt', '当前组测速')) +
                    ib('proxyOptions', 'more', '代理显示') :
                          ib('add', 'plus', '添加订阅'),
        (profiles.some(p => p.type !== 'file') && section === 0 ? ib('update', 'refresh', '更新全部订阅') :
                                                                  '') +
            ib('add', 'plus', '添加订阅'),
        ''
      ][page];
  main.innerHTML = [home, proxy, config, settings][page]();
  main.scrollTop = top;
  if ($('.strip')) $('.strip').scrollLeft = left;
  $('nav').innerHTML =
      pages
          .map(
              (t, i) => `<button data-do="page:${i}" ${page === i ? 'aria-current="page"' : ''}><span>${
                  icon(['home', 'proxy', 'file', 'settings'][i])}</span>${t}</button>`)
          .join('');
  $('#preview').innerHTML = `<span>网页原型 · 虚构数据</span><button data-do="theme">${icon('moon')}${
      flags.dark ? '浅色' : '深色'}模式</button><button data-do="scene">${icon('list')}预览状态</button>`;
}
function toggle(k, label, glyph) {
  return `<button class="line" data-do="toggle:${k}" aria-pressed="${!!flags[k]}">${
      glyph ? icon(glyph) :
              ''}<span class="fill">${label}</span><span class="switch"><i></i></span></button>`
}
const methods = ['从订阅链接导入', '扫描二维码', '从本地文件导入', '从备份恢复', '从示例应用导入'];
function layout() {
  sheet(
      '首页自定义',
      order.map(
               (k, i) => `<div class="row">${
                   k === 'summary' ? '<span class="fill">当前配置</span>' :
                                     toggle(k, k === 'traffic' ? '流量统计' : '网站测试')}${
                   i ? ib(`raise:${i}`, 'up', '上移') : '<span style="width:44px"></span>'}</div>`)
              .join('') +
          '<p>连接控制固定在最上方。流量统计只在连接时显示。</p>', 'appearance')
}
function siteList() {
  sheet(
      '网站测试',
      sites.map(
               (s, i) => `<div class="row"><button class="line fill" data-do="site:${i}">${
                   mark(s)}<span class="truncate">${esc(s.name)}</span></button>${
                   i ? ib('move:' + i, 'up', '上移' + esc(s.name)) :
                       ''}${ib('remove:' + i, 'trash', '移除' + esc(s.name))}</div>`)
              .join('') +
          button('site', '＋ 添加网站') + toggle('auto', '切换节点后自动测试') +
          '<p>轻点网站编辑信息，箭头可调整顺序。原型仅返回模拟结果，不会联网。</p>')
}
function editSite(i) {
  let s = sites[i];
  sheet(
      s ? '编辑网站' : '添加网站',
      `<label>名称<input id="name" maxlength="18" placeholder="示例网站" value="${
          esc(s?.name ||
              '')}"></label><label>测试域名<input id="host" maxlength="90" placeholder="example.com" value="${
          esc(s?.host ||
              '')}" autocomplete="off"></label><small id="error">仅用于演示，请勿填写私密地址。</small>${
          button('save:' + (s ? i : sites.length), '保存')}`,
      'sites')
}
function clearResults() {
  sites.forEach(s => {
    s.ms = null;
    s.busy = false;
    s.run = null
  })
}
function testSites(i) {
  const list = sites[i] ? [sites[i]] : sites;
  list.forEach((s, j) => {
    if (s.busy) return;
    s.busy = true;
    const run = s.run = Symbol();
    setTimeout(() => {
      if (run !== s.run) return;
      s.busy = false;
      s.ms = (s.host.endsWith('.invalid') ? -1 : s.base + Math.floor(Math.random() * 12));
      paintResults();
    }, 480 + 130 * j)
  });
  paintResults();
}
function paintResults() {
  document.querySelectorAll('.sites [aria-live]').forEach((el, i) => el.innerHTML = siteResult(sites[i]))
}
function connections() {
  sheet('实时连接', `<p>模拟连接，显示其中 3 条</p>${details([
          ['浏览器 · example.com', mode === 2 ? '直连' : nodes[selected].name],
          ['播放器 · video.example', '直连'],
          ['阅读 · book.example', mode === 2 ? '直连' : nodes[selected].name]
        ])}${line('logs', 'file', '运行日志')}`)
}
let regionScroll = 0;
function go(i) {
  scroll[page] = main.scrollTop;
  if ($('.strip')) regionScroll = $('.strip').scrollLeft;
  page = i;
  render();
  main.scrollTop = scroll[i];
  if ($('.strip')) $('.strip').scrollLeft = regionScroll;
}
function selectNode(i) {
  const g = page === 1 ? activeGroup() : mainGroup();
  if (!g || g.automatic || !g.ids.includes(i)) return;
  choices.set(choiceKey(g), i);
  selected = currentChoice(mainGroup());
  recent = [i, ...recent.filter(x => x !== i)];
  clearResults();
  dialog.close();
  render();
  if (flags.auto && online) testSites();
  notify(`已选择 ${nodes[i].name}${mode === 2 ? ' · 当前为直连模式' : ''}`)
}
function setProfile(i) {
  profile = i;
  changeMode(mode);
  dialog.close();
  render();
  notify('当前配置已切换')
}
function action(raw) {
  if (logAction(raw) || draftAction(raw) || prefAction(raw) || featureAction(raw)) return;
  const [a, key] = raw.split(':'), i = Number(key);
  switch (a) {
    case 'close':
      if (draft) {
        leaveEditor(false);
        return
      }
      finishApps();
      restorePlan = null;
      dialog.close();
      return;
    case 'page':
      go(i);
      return;
    case 'scene':
      sheet(
          '预览状态',
          '<p>切换前三种场景会重置示例配置和备份。</p>' +
              ['首次使用', '未连接', '已连接'].map((t, j) => line('sceneSet:' + j, '', t)).join('') +
              line('reminder', 'help', '模拟上游更新提醒') + line('osDemo', 'bolt', '系统操作与异常场景'));
      return;
    case 'osDemo':
      sheet(
          '系统操作与异常场景',
          note('所有操作仅影响本页示例。不会请求权限或启动系统服务。') +
              line('osPower:toggle', 'power', '快捷设置图块 · 切换服务') +
              (prefs.hide_app_icon_title ? note('图标已隐藏，桌面快捷操作不可用。') :
                                           line('osPower:start', 'power', '桌面快捷方式 · 启动') +
                       line('osPower:stop', 'power', '桌面快捷方式 · 停止')) +
              line('externalDemo', 'link', '从外部链接添加配置') +
              line('vpnDemo', 'shield', '首次 VPN 授权') + line('brokenDemo', 'box', '安装包不完整') +
              line('crashDemo', 'journal', '应用崩溃') + line('badLog', 'file', '日志文件无效') +
              line('updateFailed', 'refresh', '订阅更新失败') +
              (loadedProviders().length ? line('providerFail', 'refresh', '集合更新失败与重试') : ''),
          'scene');
      return;
    case 'updateFailed': {
      const j = profiles.findIndex(p => p.type !== 'file');
      sheet(
          '更新失败',
          note(j >= 0 ? '示例订阅更新超时，保留上一次的配置。' : '暂无可更新的订阅。') +
              (j >= 0 ? button('edit:' + j, '编辑配置') : button('add', '添加订阅')),
          'osDemo');
      return;
    }
    case 'osPower':
      dialog.close();
      if (!profiles.length && key !== 'stop') {
        action('add');
        return
      }
      if (key === 'toggle' || online !== (key === 'start'))
        action('power');
      else
        notify(online ? '服务已启动' : '服务已停止');
      return;
    case 'externalDemo':
      beginEdit('import', 0);
      draft.data.name = '外部链接示例';
      draft.data.interval = '15';
      editor();
      return;
    case 'vpnDemo':
      if (!profiles[profile]) {
        action('profiles');
        return
      }
      online = false;
      clearResults();
      render();
      sheet(
          'VPN 授权演示',
          note('正式版首次启动 VPN 时由系统请求授权。取消后保持未连接。') +
              button('osPower:start', '模拟允许') + line('close', '', '取消'));
      return;
    case 'brokenDemo':
      sheet('安装包不完整', cmod.broken.map(s => note(esc(s))).join(''), 'osDemo');
      return;
    case 'crashDemo':
      sheet(
          '应用异常退出',
          note('仅演示诊断页面，不读取系统日志。') +
              '<pre class="log-export">ClashMod 1.0.0 · 模拟记录\nExampleException</pre>',
          'osDemo');
      return;
    case 'badLog':
      sheet('日志文件无效', note('示例日志无法读取。') + button('logs', '返回运行日志'), 'osDemo');
      return;
    case 'sceneSet':
      if (logView) {
        logView = '';
        openedLog = null;
        $('#app').classList.remove('reading-logs')
      }
      savedDemo = null;
      restorePlan = null;
      profiles = i ? demoProfiles() : [];
      profile = i ? 0 : -1;
      online = i === 2;
      prefs.inherit = true;
      choices.clear();
      providerStates.clear();
      delete prefs.lastGroup;
      changeMode(inheritedMode());
      start = Date.now() - 9378000;
      section = 0;
      clearResults();
      dialog.close();
      scroll.fill(0);
      go(0);
      main.scrollTop = 0;
      return;

    case 'theme':
      useSystem = false;
      applyTheme(!flags.dark);
      return;
    case 'toggle': {
      const k = key || 'dark';
      flags[k] = !flags[k];
      document.documentElement.classList.toggle('dark', flags.dark);
      render();
      if (dialog.open) {
        if (k === 'auto')
          siteList();
        else
          layout()
      }
      return;
    }
    case 'layout':
      layout();
      return;
    case 'raise':
      order.splice(i - 1, 0, order.splice(i, 1)[0]);
      render();
      layout();
      return;
    case 'mode':
      prefs.inherit = false;
      changeMode(i);
      break;
    case 'power':
      if (!profiles[profile]) {
        action('profiles');
        return
      }
      online = !online;
      resetSession();
      break;
    case 'choose':
      if (!online) {
        notify('启动服务后可选择节点');
        return
      }
      sheet(
          '选择代理',
          mode === 2 ? '<p>直连模式下不使用代理。</p>' + button('rule', '切换到规则模式') :
                       nodes
                           .map(
                               n => line(
                                   'pick:' + n.id, 'proxy', n.name,
                                   rate(n.ms) + (n.id === selected ? icon('check') : '')))
                           .join(''));
      return;
    case 'rule':
      prefs.inherit = false;
      changeMode(0);
      render();
      action('choose');
      return;
    case 'profiles':
      if (!profiles.length) {
        action('add');
        return
      }
      sheet(
          '切换配置',
          profiles.map((p, j) => line('use:' + j, 'file', esc(p.name), j === profile ? icon('check') : ''))
                  .join('') +
              button('add', '＋ 添加订阅'));
      return;
    case 'connections':
      connections();
      return;
    case 'sites':
      siteList();
      return;
    case 'site':
      editSite(i);
      return;
    case 'save': {
      let name = $('#name').value.trim(),
          host = $('#host').value.trim().replace(/^https?:\/\//i, '').replace(/\/$/, '');
      if (!name || !/^([a-z\d-]+\.)+[a-z]{2,}$/i.test(host)) {
        $('#error').textContent = '请填写名称和域名，例如 example.com';
        $('#error').className = 'bad';
        return
      }
      const old = sites[i];
      sites[i] = {name, host, mark: host === old?.host ? old.mark : null, base: old?.base || 146, ms: null};
      render();
      siteList();
      return;
    }
    case 'move':
      sites.splice(i - 1, 0, sites.splice(i, 1)[0]);
      render();
      siteList();
      return;
    case 'remove':
      sites.splice(i, 1);
      render();
      siteList();
      return;
    case 'test':
      if (!sites.length)
        siteList();
      else
        testSites(i);
      return;
    case 'add':
      sheet(
          '添加订阅',
          methods.map((t, j) => line('import:' + j, ['link', 'scan', 'file', 'box', 'proxy'][j], t))
                  .join('') +
              line('providerInfo', 'help', '查看示例应用详情') +
              '<p>正式版还会显示提供订阅的兼容应用。原型仅使用示例数据，不读取应用列表、剪贴板、相机或文件。</p>');
      return;
    case 'use':
      setProfile(i);
      return;
    case 'section':
      section = i;
      break;
    case 'profile':
      sheet(
          esc(profiles[i].name),
          line('use:' + i, 'check', '使用此配置') +
              (profiles[i].type !== 'file' ? line('update:' + i, 'refresh', '更新订阅') : '') +
              line('edit:' + i, 'file', '编辑配置') + line('duplicate:' + i, 'box', '创建副本') +
              (!['file', 'external'].includes(profiles[i].type) ? line('qr:' + i, 'scan', '分享二维码') :
                                                                  '') +
              `<button class="line danger" data-do="delete:${i}">删除配置</button>`);
      return;
    case 'delete':
      popup('删除配置？', `<p>将从本机删除“${esc(profiles[i].name)}”。此操作无法撤销。</p>${button('confirm:' + i, '删除')}`);
      return;
    case 'confirm':
      providerStates.delete(profiles[i].uid);
      profiles.splice(i, 1);
      if (i < profile)
        profile--;
      else if (i === profile) {
        profile = -1;
        online = false;
        resetSession()
      }
      dialog.close();
      break;
    case 'update':
      profiles.forEach((p, j) => {
        if ((!key || j === i) && p.type !== 'file') p.age = '刚刚更新'
      });
      dialog.close();
      notify('模拟更新完成');
      break;
    case 'pick':
      selectNode(i);
      return;
    case 'fav':
      nodes[i].fav = !nodes[i].fav;
      break;
    case 'group':
      prefs.lastGroup = groupNames()[i].name;
      break;
    case 'filter':
      filter = i;
      break;
    case 'sort':
      sortMode = (sortMode + 1) % 3;
      break;
    case 'locate':
      filter = 0;
      query = '';
      render();
      $('.node.chosen').scrollIntoView({block: 'center'});
      return;
    case 'speed':
      if (testing) return;
      const measured = activeGroup();
      if (!measured) return;
      testing = true;
      setTimeout(() => {
        nodes.filter(n => measured.ids.includes(n.id))
            .forEach(n => n.ms = Math.max(1, n.ms + Math.floor(Math.random() * 11) - 5));
        testing = false;
        render();
        notify('模拟测速完成')
      }, 650);
      break;
  }
  render();
}
let hold, origin, blocked;
document.addEventListener('pointerdown', e => {
  blocked = null;
  const el = e.target.closest('.sites [data-do^="test:"]');
  if (!el) return;
  origin = [e.clientX, e.clientY];
  hold = setTimeout(() => {
    blocked = el;
    editSite(Number(el.dataset.do.split(':')[1]))
  }, 550);
});
document.addEventListener('pointermove', e => {
  if (origin && Math.hypot(e.clientX - origin[0], e.clientY - origin[1]) > 8) clearTimeout(hold)
});
for (const event of ['pointerup', 'pointercancel'])
  document.addEventListener(event, () => {
    clearTimeout(hold);
    origin = null
  });
// Keep the settings drawer mounted so cancellation preserves its scroll and focus.
function chooseSetting(select) {
  const picker = document.createElement('dialog');
  picker.className = 'popup';
  picker.setAttribute('aria-labelledby', 'choice-title');
  picker.innerHTML = `<h2 id="choice-title">${esc(select.closest('label').querySelector('span').textContent)}</h2>
    <div class="popup-body">${Array.from(select.options, (option, index) =>
      `<label class="setting-choice"><input type="radio" name="choice" value="${index}" ${option.selected ? 'checked autofocus' : ''}>${esc(option.text)}</label>`).join('')}</div>
    <div class="popup-actions"><button>取消</button></div>`;
  picker.querySelector('button').onclick = () => picker.close();
  picker.onclick = e => {
    const rect = picker.getBoundingClientRect();
    if (e.target === picker && (e.clientX < rect.left || e.clientX > rect.right || e.clientY < rect.top || e.clientY > rect.bottom)) picker.close();
  };
  picker.onchange = e => {
    e.stopPropagation();
    select.selectedIndex = Number(e.target.value);
    picker.close();
    select.dispatchEvent(new Event('change', {bubbles:true}));
  };
  picker.querySelector('input:checked')?.addEventListener('click', () => picker.close());
  picker.onclose = () => picker.remove();
  document.body.append(picker);
  picker.showModal();
}
const settingSelect = 'select[data-pref]:enabled,select[data-advanced]:enabled';
dialog.addEventListener('mousedown', e => {
  if (e.target.matches(settingSelect)) e.preventDefault();
});
dialog.addEventListener('click', e => {
  if (!e.target.matches(settingSelect)) return;
  e.preventDefault();
  chooseSetting(e.target);
});
dialog.addEventListener('keydown', e => {
  if (!e.target.matches(settingSelect) || !['Enter',' ','ArrowDown','ArrowUp'].includes(e.key)) return;
  e.preventDefault();
  chooseSetting(e.target);
});
document.addEventListener('click', e => {
  const el = e.target.closest('[data-do]');
  if (el && el !== blocked)
    action(el.dataset.do);
  else if (e.target === dialog) {
    const box = dialog.getBoundingClientRect();
    if (e.clientX < box.left || e.clientX > box.right || e.clientY < box.top || e.clientY > box.bottom)
      action(dialog.classList.contains('popup') ? dialog.dataset.back : 'close');
  }
});
dialog.addEventListener('cancel', e => {
  e.preventDefault();
  action(dialog.dataset.back || 'close');
});
let dragStart;
dialog.addEventListener('pointerdown', e => {
  if (!e.target.closest('.grip')) return;
  dragStart = e.clientY;
  e.target.setPointerCapture(e.pointerId);
});
dialog.addEventListener('pointermove', e => {
  if (dragStart != null) dialog.style.translate = `0 ${Math.max(0, e.clientY - dragStart)}px`;
});
for (const event of ['pointerup','pointercancel']) dialog.addEventListener(event, e => {
  if (dragStart == null) return;
  const distance = e.clientY - dragStart;
  dragStart = null;
  dialog.style.translate = '';
  if (event === 'pointercancel' || Math.abs(distance) < 6) return;
  blocked = e.target;
  if (distance > 56) action('close');
});
main.addEventListener('input', e => {
  if (e.target.id === 'query') {
    query = e.target.value;
    $('#nodeList').innerHTML = nodeList()
  }
});
setInterval(() => {
  if (page || logView || !online || document.hidden || dialog.open) return;
  if ($('time')) $('time').textContent = clock();
  if ($('.chart') && Math.floor(Date.now() / 1000) % 3 === 0) {
    samples.shift();
    samples.push(Math.round(20 + Math.random() * 65));
    $('.chart').innerHTML = plot();
    $('#upload').textContent = 100 + Math.round(Math.random() * 60);
    $('#download').textContent = (samples.at(-1) / 20).toFixed(1)
  }
}, 1000);
document.documentElement.classList.toggle('dark', flags.dark);
render();

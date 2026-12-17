'use strict';
// Pending edits and file changes are local to the editor until Commit.
let draft = null;
const sampleFiles = () => [{name: 'config.yaml', body: 'mode: rule\n# 示例主配置'}, {
  name: 'providers',
  children: [
    {name: 'rules.yaml', body: 'payload:\n  - DOMAIN-SUFFIX,example.com'},
    {name: 'media', children: [{name: 'video.yaml', body: 'payload:\n  - DOMAIN,video.example'}]}
  ]
}];
const sources = [
  'https://subscription.invalid/demo.yaml', 'https://subscription.invalid/qr.yaml',
  'https://subscription.invalid/alternate.yaml'
];
function beginEdit(kind, i) {
  const old = profiles[i], create = kind === 'import', copy = kind === 'duplicate';
  const data = create ? {
    name: ['示例订阅', '扫码订阅', '示例文件', '', '应用订阅'][i],
    type: i === 2 ? 'file' :
        i === 4   ? 'external' :
                    'url',
    age: i === 2 ? '本地文件' : '刚刚更新',
    source: i === 1 ? sources[1] :
        i === 2     ? '' :
                      sources[0]
  } :
                        structuredClone(old);
  data.type ??= data.total ? 'url' : 'file';
  if (copy) {
    data.type = 'file';
    data.age = '本地文件';
    // ProfileManager.clone preserves source and interval as read-only metadata.
    delete data.total;
  }
  data.files ??= sampleFiles();
  if (!create && !old.files) data.files[0].body += `\nname: ${old.uid}`;
  if (create) data.files[0].body += `\nname: sample-${i}`;
  if (create && i === 2) data.files[0].body = '';
  draft = {data, kind, i, path: [], dirty: copy || create};
  editor();
}
function editor() {
  draft.path = [];
  const {data: p, kind, i} = draft, local = p.type === 'file';
  const source = local ?
      badgeLine('file:0', 'file', 'config.yaml', p.files[0].body ? '本地配置文件' : '请先导入示例文件') +
          (p.source ? note(`本地副本不自动更新。原来源和间隔只读。<br>${esc(p.source)} · ${
                          p.interval ? esc(String(p.interval)) + ' 分钟' : '未设置'}`) :
                      '') :
      `<label>订阅地址 · 仅示例<select id="source" ${p.type === 'external' ? 'disabled' : ''}>${
              [...sources, '']
                  .map(
                      s => `<option value="${s}" ${s === (p.source ?? sources[0]) ? 'selected' : ''}>${
                          s || '未填写'}</option>`)
                  .join('')}</select></label>
 <label>自动更新（分钟）<input type="text" inputmode="numeric" id="interval" placeholder="留空关闭，至少 15 分钟" value="${
          esc(String(p.interval ?? ''))}"></label>`;
  sheet(
      kind === 'duplicate'  ? '创建本地副本' :
          kind === 'import' ? methods[i] :
                              '编辑配置',
      `<label>配置名称<input id="name" maxlength="40" autocomplete="off" value="${esc(p.name)}"></label>` +
          source + switchDraft(p.ageDemo) + line('files', 'file', '浏览文件') +
          '<small id="editError" role="alert" class="bad"></small>' +
          button(kind === 'import' ? 'create:' + i : 'apply:' + i, '保存') +
          note('仅使用示例。保存后可在配置列表中选用。'),
      'leaveEdit');
}
function switchDraft(hasKey) {
  return line('demoKey', 'shield', 'Age 私钥', marker(hasKey ? '已设示例' : '未设置'))
}
function leaveEditor(back) {
  if (dialog.querySelector('[data-do^="discard:"]')) {
    editor();
    return
  }
  if (draft.dirty) {
    popup('退出而不保存', '<p>这次编辑的内容和文件改动都会丢失。</p>' +
        button('discard:' + Number(back), '放弃修改'), 'editor');
    return
  }
  discardEditor(back);
}
function discardEditor(back) {
  const {kind, i} = draft;
  draft = null;
  if (!back)
    dialog.close();
  else
    action(kind === 'import' ? 'add' : 'profile:' + i);
}
function commitEditor() {
  const {kind, data: p, i} = draft, error = $('#editError');
  if (!p.name.trim()) {
    error.textContent = '请填写配置名称';
    return
  }
  if (p.type !== 'file') {
    if (p.source === '') {
      error.textContent = '请选择示例地址';
      return
    }
    if (p.interval &&
        (!/^\d+$/.test(p.interval) || !Number.isSafeInteger(+p.interval) || +p.interval < 15)) {
      error.textContent = '请输入至少 15 分钟的整数，留空关闭自动更新';
      return
    }
  } else if (!p.files[0].body) {
    error.textContent = '请先导入主配置文件';
    return
  }
  p.name = p.name.trim();
  if (kind === 'edit') {
    if (contentOf(profiles[i]) !== contentOf(p)) providerStates.delete(p.uid);
    profiles[i] = p;
  } else {
    p.uid = 'added' + serial++;
    profiles.push(p);
    section = 0
  }
  draft = null;
  dialog.close();
  render();
  notify(kind === 'edit' ? '已保存示例更改' : '已保存，可在配置列表中选择使用');
}
function directory() {
  return draft.path.reduce((files, i) => files[i].children, draft.data.files)
}
function browse() {
  const root = !draft.path.length, files = directory();
  sheet(
      root ? '浏览文件' :
             esc(draft.path.reduce((dir, i) => dir.children[i], {children: draft.data.files}).name),
      files.map(
               (f, j) => root && j && !files[0].body ?
                   '' :
                   `<div class="row">${
                       line(
                           'file:' + j, 'file', esc(f.name) + (f.children ? '/' : ''),
                           marker(
                               f.children ? '目录' :
                                   f.body ? '' :
                                            '空文件'))}${
                       !root && f.children ? ib('folderMenu:' + j, 'more', '管理目录') : ''}</div>`)
              .join('') +
          (root ? '' : button('fileName:new', '导入新文件')) +
          note('仅在本次编辑中预览示例文件，保存后生效。'),
      'popDir');
}
function fileMenu(j) {
  const f = directory()[j], sub = draft.path.length > 0;
  if (f.children) {
    draft.path.push(j);
    browse();
    return
  }
  sheet(
      esc(f.name),
      `<pre class="log-export">${esc(f.body || '暂无内容')}</pre>` +
          (sub || draft.data.type !== 'url' ? line('replaceFile:' + j, 'down', '导入示例文件') : '') +
          (f.body ? line('exportFile:' + j, 'up', '导出文件') : '') +
          (sub ? line('fileName:' + j, 'file', '重命名') + line('removeFile:' + j, 'trash', '删除文件') :
                 '') +
          '<p class="note" id="fileStatus">仅展示虚构文本。未打开系统文件。</p>',
      'files');
}
function draftAction(raw) {
  const [a, k] = raw.split(':'), i = Number(k);
  switch (a) {
    case 'edit':
    case 'duplicate':
      beginEdit(a, i);
      break;
    case 'import':
      if (i === 3)
        restore();
      else if (i === 1)
        sheet(
            '扫描二维码',
            note('离线演示不会打开相机。') + button('scan:success', '使用示例扫码结果') +
                line('scan:denied', '', '模拟权限受限') + line('scan:failed', '', '模拟识别失败') +
                line('add', '', '取消扫码'),
            'add');
      else
        beginEdit(a, i);
      break;
    case 'scan':
      if (k === 'success')
        beginEdit('import', 1);
      else
        sheet(
            '无法扫描',
            note(k === 'denied' ? '相机权限受限，请前往设置开启。' : '识别失败，请重试。') +
                button('import:1', '重新扫描'),
            'add');
      break;
    case 'providerInfo':
      sheet(
          '示例订阅应用',
          note('正式版在系统中查看兼容应用详情。预览未读取安装列表。') +
              button('import:4', '使用示例应用导入'),
          'add');
      break;
    case 'editor':
      editor();
      break;
    case 'leaveEdit':
      leaveEditor(true);
      break;
    case 'discard':
      discardEditor(!!i);
      break;
    case 'apply':
    case 'create':
      commitEditor();
      break;
    case 'demoKey':
      sheet(
          'Age 私钥',
          note('仅验证示例选项，不输入或保存真实密钥。') + line('setKey:valid', 'shield', '使用有效示例') +
              line('setKey:invalid', '', '尝试无效示例') + line('setKey:empty', 'trash', '清除私钥') +
              '<small class="bad" role="alert" id="keyError"></small>',
          'editor');
      break;
    case 'setKey':
      if (k === 'invalid') {
        $('#keyError').textContent = '私钥无效，未更改原设置。';
        break;
      }
      draft.data.ageDemo = k === 'valid';
      draft.dirty = true;
      editor();
      break;
    case 'files':
      browse();
      break;
    case 'popDir':
      if (draft.path.length) {
        draft.path.pop();
        browse()
      } else
        editor();
      break;
    case 'folderMenu':
      sheet(
          esc(directory()[i].name),
          line('fileName:' + i, 'file', '重命名') + line('removeFile:' + i, 'trash', '删除目录'), 'files');
      break;
    case 'file':
      fileMenu(i);
      break;
    case 'replaceFile':
      if (!draft.path.length && draft.data.type === 'external') {
        $('#fileStatus').textContent = '外部应用来源无法写入主配置，示例保留原内容。';
        break
      }
      directory()[i].body = '# 示例导入\n' + (draft.path.length ? 'payload: []' : 'mode: rule');
      draft.dirty = true;
      fileMenu(i);
      break;
    case 'exportFile':
      $('#fileStatus').textContent = '已模拟导出，未写入磁盘';
      break;
    case 'removeFile':
      if (draft.path.length) {
        directory().splice(i, 1);
        draft.dirty = true;
        browse()
      }
      break;
    case 'fileName':
      popup(
          k === 'new' ? '导入新文件' : '重命名',
          `<label>文件名<input id="fileName" maxlength="64" value="${
              k === 'new' ?
                  'sample.yaml' :
                  esc(directory()[i]
                          .name)}"></label><small id="fileError" role="alert" class="bad"></small>` +
              button('saveFile:' + k, '确定'),
          'files');
      break;
    case 'saveFile': {
      const name = $('#fileName').value.trim(), files = directory();
      if (!name || /[\\/:*?"<>|]/.test(name) || /^\.{1,2}$/.test(name) ||
          files.some((f, j) => j !== i && f.name === name)) {
        $('#fileError').textContent = '请使用有效且不重复的文件名';
        break
      }
      if (k === 'new')
        files.push({name, body: '# 示例资源\npayload: []'});
      else
        files[i].name = name;
      draft.dirty = true;
      browse();
      break;
    }
    default:
      return false;
  }
  return true;
}
document.addEventListener('input', ({target}) => {
  if (draft && ['name', 'interval', 'source'].includes(target.id)) {
    draft.data[target.id] = target.value;
    draft.dirty = true
  }
});

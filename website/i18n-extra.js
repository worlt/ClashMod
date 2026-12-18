'use strict';
[
  ['网页原型 · 虚构数据', 'Web prototype · Sample data'], ['网页原型', 'Web prototype'], ['虚构数据', 'Fictional sample data'],
  ['香港', 'Hong Kong'], ['日本', 'Japan'], ['新加坡', 'Singapore'], ['美国', 'United States'], ['德国', 'Germany'], ['英国', 'United Kingdom'], ['韩国', 'South Korea'],
  ['主力订阅', 'Primary subscription'], ['备用订阅', 'Backup subscription'], ['本地配置', 'Local profile'], ['本地文件', 'Local file'],
  ['当前代理', 'Current proxy'], ['当前配置', 'Current profile'], ['点击开关连接', 'Tap power to connect'], ['断开连接', 'Disconnect'], ['网站测试', 'Site tests'],
  ['测试中', 'Testing'], ['超时', 'Timed out'], ['测试全部网站', 'Test all sites'], ['管理测试网站', 'Manage test sites'], ['添加网站', 'Add site'],
  ['点击测试，长按编辑', 'Tap to test, hold to edit'], ['欢迎使用 ClashMod', 'Welcome to ClashMod'], ['添加配置以开始使用', 'Add a profile to get started'],
  ['从备份恢复', 'Restore from backup'], ['尚未选择配置', 'No profile selected'], ['剩余', 'Remaining '], ['天', ' days'], ['代理选择', 'Proxy'], ['流媒体', 'Streaming'],
  ['自动选择', 'Auto select'], ['服务未启动', 'Service is stopped'], ['连接后可切换代理组和节点。', 'Connect to switch proxy groups and nodes.'],
  ['先选择一个已保存的配置，再启动服务。', 'Choose a saved profile before starting the service.'], ['启动服务', 'Start service'], ['直连模式', 'Direct mode'],
  ['当前不使用代理组。', 'Proxy groups are not used in direct mode.'], ['切换到规则模式', 'Switch to Rule mode'], ['搜索节点或协议', 'Search nodes or protocols'],
  ['最近使用', 'Recent'], ['默认排序', 'Default order'], ['名称排序', 'Name'], ['延迟排序', 'Latency'], ['定位当前节点', 'Locate current node'],
  ['没有符合条件的节点', 'No matching nodes'], ['此组自动选择节点，不能手动切换。', 'This group selects nodes automatically. Manual selection is unavailable.'],
  ['还没有配置', 'No profiles yet'], ['从文件恢复', 'Restore from file'], ['更新全部订阅', 'Update all subscriptions'], ['当前组测速', 'Test current group'],
  ['预览状态', 'Preview state'], ['浅色', 'Light'], ['深色', 'Dark'], ['从订阅链接导入', 'Import from subscription URL'], ['扫描二维码', 'Scan QR code'],
  ['从本地文件导入', 'Import from local file'], ['从示例应用导入', 'Import from sample app'], ['首页自定义', 'Customize home'], ['流量统计', 'Traffic'],
  ['连接控制固定在最上方。流量统计只在连接时显示。', 'Connection controls stay at the top. Traffic appears only while connected.'],
  ['轻点网站编辑信息，箭头可调整顺序。原型仅返回模拟结果，不会联网。', 'Tap a site to edit it. Use arrows to reorder. Results are simulated, with no network access.'],
  ['编辑网站', 'Edit site'], ['名称', 'Name'], ['测试域名', 'Test domain'], ['仅用于演示，请勿填写私密地址。', 'For demonstration only. Do not enter private addresses.'],
  ['实时连接', 'Live connections'], ['模拟连接，显示其中 3 条', 'Simulated connections, showing 3'], ['浏览器', 'Browser'], ['播放器', 'Media player'], ['阅读', 'Reading'],
  ['分应用代理', 'Per-app routing'], ['访问控制模式', 'Access control mode'], ['搜索应用名称或包名', 'Search apps by name or package'],
  ['全选', 'Select all'], ['全不选', 'Select none'], ['反选', 'Invert selection'], ['列表选项', 'List options'], ['排序依据', 'Sort by'], ['反序', 'Reverse order'],
  ['显示系统应用', 'Show system apps'], ['从剪贴板导入', 'Import from clipboard'], ['导出到剪贴板', 'Export to clipboard'], ['重新加载列表', 'Reload list'],
  ['示例浏览器', 'Sample browser'], ['示例视频', 'Sample video'], ['示例音乐', 'Sample music'], ['示例系统应用', 'Sample system app'], ['没有符合条件的应用', 'No matching apps'],
  ['运行日志', 'Runtime logs'], ['收起', 'Dismiss'], ['返回', 'Back'], ['取消', 'Cancel'], ['保存', 'Save'], ['清空', 'Clear'], ['未填写', 'Not set'], ['新条目', 'New item'],
  ['请填写条目', 'Enter an item'], ['键和值都需要填写', 'Enter both key and value'], ['仅可选用虚构示例。', 'Use fictional examples only.'],
  ['请只填写示例数据。', 'Enter fictional sample data only.'], ['示例', 'Example'], ['项', ' items'], ['个连接', ' connections'], ['个节点', ' nodes'],
  ['模拟剪贴板为空', 'Simulated clipboard is empty'], ['已选择', 'Selected '], ['场景', ' scene'], ['已切换演示外观', 'Demo theme changed'],
  ['列表已更改，已模拟重启服务', 'List changed. Service restart simulated.'], ['剪贴板没有匹配到当前已加载的应用，原选择未更改。', 'No clipboard entries matched loaded apps. The selection was unchanged.'],
  ['选择配置', 'Choose profile'], ['选择节点', 'Choose node'], ['Favorites', 'Favorites'], ['首次使用', 'First use'], ['已连接', 'Connected'], ['未连接', 'Disconnected'],
  ['ClashMod \u66f4\u65b0\u63d0\u9192', 'ClashMod update reminders'],
  ['CMFA \u66f4\u65b0\u63d0\u9192', 'CMFA update reminders']
].forEach(([zh, en]) => prototypeTranslations.set(zh, en));

(() => {
  const languageButton = document.createElement('button');
  languageButton.id = 'prototype-language-toggle';
  languageButton.type = 'button';
  languageButton.className = 'prototype-language-toggle';
  languageButton.addEventListener('click', () => setPrototypeLanguage(currentPrototypeLanguage === 'en' ? 'zh' : 'en'));
  document.body.append(languageButton);

  const textOrigins = new WeakMap();
  const attributeOrigins = new WeakMap();
  const terms = [...prototypeTranslations.entries()].sort((a, b) => b[0].length - a[0].length);
  let currentPrototypeLanguage = 'en';

  function translate(value, english) {
    let result = value;
    if (english) for (const [zh, en] of terms) result = result.replaceAll(zh, en);
    return result;
  }

  const originalTitle = document.title;
  function applyLanguage(language, root = document.body) {
    if (language) currentPrototypeLanguage = language === 'zh' ? 'zh' : 'en';
    document.documentElement.lang = currentPrototypeLanguage === 'zh' ? 'zh-CN' : 'en';
    document.title = translate(originalTitle, currentPrototypeLanguage === 'en');
    const languageLabel = currentPrototypeLanguage === 'zh' ? 'English' : '中文';
    if (languageButton.textContent !== languageLabel) languageButton.textContent = languageLabel;
    const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
    const translateText = node => {
      if (!textOrigins.has(node)) textOrigins.set(node, node.nodeValue);
      const original = textOrigins.get(node);
      const replacement = translate(original, currentPrototypeLanguage === 'en');
      if (node.nodeValue !== replacement) node.nodeValue = replacement;
    };
    if (root.nodeType === Node.TEXT_NODE) translateText(root);
    let node;
    while ((node = walker.nextNode())) translateText(node);
    const elements = root.nodeType === Node.ELEMENT_NODE ? [root, ...root.querySelectorAll('*')] : [];
    for (const element of elements) {
      for (const name of ['aria-label', 'title', 'placeholder', 'alt']) {
        if (!element.hasAttribute(name)) continue;
        let saved = attributeOrigins.get(element);
        if (!saved) attributeOrigins.set(element, saved = new Map());
        if (!saved.has(name)) saved.set(name, element.getAttribute(name));
        const original = saved.get(name);
        const replacement = translate(original, currentPrototypeLanguage === 'en');
        if (element.getAttribute(name) !== replacement) element.setAttribute(name, replacement);
      }
    }
  }

  window.setPrototypeLanguage = language => {
    applyLanguage(language);
    localStorage.setItem('clashmod-language', currentPrototypeLanguage);
    window.parent.postMessage({type: 'clashmod-language', language: currentPrototypeLanguage}, '*');
  };

  const saved = localStorage.getItem('clashmod-language');
  const initial = saved === 'zh' || (!saved && navigator.language.toLowerCase().startsWith('zh')) ? 'zh' : 'en';
  applyLanguage(initial);
  new MutationObserver(records => {
    // Translate only newly rendered fragments. Rescanning the complete page after each
    // DOM update caused repeated full-tree work during page changes and chart refreshes.
    for (const record of records) {
      for (const added of record.addedNodes) applyLanguage(null, added);
    }
  }).observe(document.body, {childList: true, subtree: true});
  window.addEventListener('message', event => {
    if (event.data?.type === 'clashmod-language' && ['en', 'zh'].includes(event.data.language)) {
      applyLanguage(event.data.language);
      localStorage.setItem('clashmod-language', currentPrototypeLanguage);
    }
  });
})();

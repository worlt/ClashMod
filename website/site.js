'use strict';
const translations = new Map([
  ['体验演示','Live demo'],['功能介绍','Features'],['下载安装','Download'],['界面预览','Screenshots'],['跳到交互演示','Skip to demo'],
  ['在手机上，','Manage your'],['管理你的连接。','connections on Android.'],['获取 Android 正式版','Get the Android app'],['查看迁移指南','Migration guide'],
  ['直接点按演示界面，或左右滑动切换页面','Tap the demo or swipe to switch screens'],['已连接','Connected'],['未连接','Disconnected'],['首次使用','First use'],['切换深浅色','Toggle theme'],['网页原型，非实机界面。实际功能与显示以 Android 实机为准。','Interactive web prototype, not an Android screenshot. The app may differ.'],
  ['全屏演示','Full-screen demo'],['网页原型 · 虚构数据 · 非实机','Web prototype · Sample data · Not a device'],['ANDROID 客户端','ANDROID APP'],['日常连接管理，需要的功能都在这里','Everyday connection management'],
  ['手机','Phone'],['平板','Tablet'],['预览设备','Preview device'],['网页原型 · 虚构数据','Web prototype · Sample data'],['切换外观','Toggle appearance'],['预览状态','Preview state'],['浅色模式','Light mode'],['深色模式','Dark mode'],
  ['配置与订阅','Profiles and subscriptions'],['节点与连接','Proxies and connections'],['备份迁移','Backup and migration'],['规则与分应用','Rules and per-app routing'],['状态与日志','Status and logs'],['外观与帮助','Appearance and help'],['应用界面支持 8 种语言','App interface in 8 languages'],['默认跟随系统语言，也可在设置中手动切换。系统语言不受支持时，默认显示英语。','The app follows your system language by default, with a manual selector in Settings. English is used if your system language is unsupported.'],['支持的应用语言','Supported app languages'],['简体中文','Simplified Chinese'],['日本語','Japanese'],['한국어','Korean'],['Русский','Russian'],['Tiếng Việt','Vietnamese'],['繁體中文（香港）','Traditional Chinese (Hong Kong)'],['繁體中文（台灣）','Traditional Chinese (Taiwan)'],['正式版 · 1.0.2','Stable · 1.0.2'],['下载 ClashMod for Android','Download ClashMod for Android'],['安装信息','Installation'],['网页 UI 演示','WEB UI PROTOTYPE'],['先在浏览器里看看页面和交互','Explore the screens and interactions'],['隐私说明','Privacy policy']
  ,['ClashMod 是基于 Clash Meta for Android、使用 Mihomo 核心的 Android 客户端。管理本地配置和订阅、选择代理节点，也能把 Clash Verge Rev 备份中的配置带到手机。','ClashMod is an Android client based on Clash Meta for Android and powered by Mihomo. Manage local profiles and subscriptions, choose proxy nodes, and bring Clash Verge Rev backups to your phone.'],
  ['网页原型，非实机界面。实际功能与显示以 Android 实机为准。','Web prototype, not an Android screenshot. Features and appearance may differ in the Android app.'],['下方配图为 prototype 网页原型截图，使用虚构数据。','Screenshots below are web prototype images using fictional sample data.'],
  ['ClashMod 是独立维护的 Android 应用。下面介绍的是实机功能，右侧手机框和界面图片则是用于预览交互的网页原型。','ClashMod is an independently maintained Android app. The features below describe the app. The phone frame and screenshots are web prototypes for previewing interactions.'],
  ['添加本地配置或远程订阅，编辑配置、切换当前配置并手动更新订阅。','Add local profiles or remote subscriptions, edit profiles, switch the active profile, and update subscriptions manually.'],
  ['通过 Android VPN 服务连接，切换代理模式和节点，查看延迟并管理收藏与最近使用。','Connect through Android VPN, switch proxy modes and nodes, check latency, and manage favorites and recent nodes.'],
  ['备份与恢复配置，可导入 ClashMod 或 Clash Verge Rev 的兼容 ZIP，并在恢复前预览内容。','Back up and restore profiles. Import compatible ClashMod or Clash Verge Rev ZIP files and preview their contents before restoring.'],
  ['管理规则资源和 Geo 数据，并选择哪些 Android 应用通过 VPN 连接。','Manage rule resources and Geo data, and choose which Android apps use the VPN.'],
  ['查看连接、流量和网站测试状态，捕捉运行日志并查看、导出历史记录。','View connection, traffic, and site-test status. Capture runtime logs and review or export history.'],
  ['切换深浅色、调整首页卡片，并在应用内查看离线帮助、隐私说明和开源许可。','Switch themes, customize home cards, and read offline help, privacy details, and open-source licenses in the app.'],
  ['ClashMod 是客户端，不提供代理节点、订阅或网络服务。使用前请准备可信的配置或订阅。','ClashMod is a client and does not provide proxy nodes, subscriptions, or network services. Prepare a trusted profile or subscription before use.'],
  ['正式 APK 与 SHA-256 校验文件托管在 GitHub Releases。多数近年 Android 手机选择 arm64-v8a；不确定设备架构时可选通用包。','Stable APKs and SHA-256 checksums are hosted on GitHub Releases. Most recent Android phones use arm64-v8a. Choose the universal package if unsure.'],
  ['下载 arm64-v8a 正式版','Download stable arm64-v8a'],['全部版本与校验文件','All releases and checksums'],['需要测试版？查看 Alpha 预发布包','Need a test build? See Alpha releases'],
  ['系统要求','Android requirement'],['正式版包名','Stable package ID'],['设备架构','Device architectures'],['升级方式','Upgrade'],['Android 5.0 或更高版本','Android 5.0 or later'],['正式版使用相同签名，可直接覆盖安装。安装前建议备份配置。','Stable builds signed with the same key can be installed over the current app. Back up profiles first.'],
  ['可在上方手机框直接点按、切换首次使用/未连接/已连接状态，也能打开全屏演示。以下图片同样由 prototype 网页原型生成，均非 Android 实机截图，数据为虚构内容。实际功能与显示以 Android 实机为准。','Tap the phone frame above, switch between first-use, disconnected, and connected states, or open the full-screen demo. Images below are web prototypes with fictional data, not Android screenshots. The app may differ.'],
  ['首页 · 网页原型','Home · web prototype'],['代理 · 网页原型','Proxies · web prototype'],['配置 · 网页原型','Profiles · web prototype'],['设置 · 深色网页原型','Settings · dark web prototype'],['ClashMod 独立维护，基于 CMFA 与 Mihomo。GPL-3.0。','ClashMod is independently maintained, based on CMFA and Mihomo. GPL-3.0.'],['项目不提供节点、订阅或代理服务。','This project does not provide nodes, subscriptions, or proxy services.'],['v1.0.2 更新记录','v1.0.2 changelog'],['请启用 JavaScript 体验交互原型。仍可查看本页介绍和原型配图。','Enable JavaScript to use the interactive prototype. This page and its screenshots remain available.']
  ,['Android','Android'],['实际功能与显示以 Android 实机为准。','The Android app may differ in features and appearance.'],['Android 5.0 或更高版本','Android 5.0 or later'],['arm64-v8a、armeabi-v7a、x86、x86_64 或通用包','arm64-v8a, armeabi-v7a, x86, x86_64, or universal'],['Alpha 是独立安装的预发布测试版，和正式版的数据分开保存。日常使用请选择上方正式版。','Alpha is a prerelease test build installed separately from stable, with separate app data. Choose the stable release for everyday use.']
]);
for(const [zh,en] of prototypeTranslations)if(!translations.has(zh))translations.set(zh,en);
const languageButton=document.querySelector('#language-toggle');
function setWebsiteLanguage(language,persist=true){
  const english=language==='en'; document.documentElement.lang=english?'en':'zh-CN';
  const walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);let node;
  const attributeOrigins=window.__clashmodAttributeOrigins??(window.__clashmodAttributeOrigins=new WeakMap());
  while((node=walker.nextNode())){const original=node.__zh??node.nodeValue.trim();if(original){node.__zh=original;const leading=node.nodeValue.match(/^\s*/)?.[0]??'',trailing=node.nodeValue.match(/\s*$/)?.[0]??'';node.nodeValue=leading+(english?(translations.get(original)??original):original)+trailing;}}
  if(languageButton){languageButton.textContent=english?'中文':'English';languageButton.setAttribute('aria-label',english?'Switch language to Chinese':'切换为英文');}
  if(persist)localStorage.setItem('clashmod-language',language);
  const frame=document.querySelector('#demo-frame');if(frame?.contentWindow)frame.contentWindow.postMessage({type:'clashmod-language',language},'*');
}
const savedLanguage=localStorage.getItem('clashmod-language');
setWebsiteLanguage(savedLanguage==='en'?'en':savedLanguage==='zh'?'zh':navigator.language.toLowerCase().startsWith('zh')?'zh':'en',false);
languageButton?.addEventListener('click',()=>setWebsiteLanguage(document.documentElement.lang==='en'?'zh':'en'));
const frame = document.querySelector('#demo-frame');
const deviceArea=document.querySelector('.device-area');
const deviceModeButtons=document.querySelectorAll('[data-device-mode]');
function setDeviceMode(mode){
  const tablet=mode==='tablet';
  document.querySelector('.stage')?.classList.toggle('tablet-preview',tablet);
  deviceModeButtons.forEach(button=>button.setAttribute('aria-pressed',String(button.dataset.deviceMode===mode)));
  const fullScreenLink=deviceArea?.querySelector('.demo-open');
  if(fullScreenLink)fullScreenLink.href=tablet?'preview.html?device=tablet':'preview.html';
  localStorage.setItem('clashmod-device-mode',tablet?'tablet':'phone');
}
deviceModeButtons.forEach(button=>button.addEventListener('click',()=>setDeviceMode(button.dataset.deviceMode)));
setDeviceMode(localStorage.getItem('clashmod-device-mode')==='tablet'?'tablet':'phone');
frame?.addEventListener('load',()=>frame.contentWindow.postMessage({type:'clashmod-language',language:document.documentElement.lang==='zh-CN'?'zh':'en'},'*'));
frame?.addEventListener('load',()=>setDeviceMode(localStorage.getItem('clashmod-device-mode')==='tablet'?'tablet':'phone'));

const status = document.querySelector('#demo-status');
document.querySelectorAll('[data-command]').forEach(button => {
  button.addEventListener('click', () => {
    frame.contentWindow.postMessage({type: 'clashmod-demo', command: button.dataset.command}, '*');
    if (button.dataset.command.startsWith('sceneSet:')) {
      document.querySelectorAll('[data-command^="sceneSet:"]').forEach(item => item.setAttribute('aria-pressed', String(item === button)));
    }
    status.textContent = button.dataset.command === 'theme' ? '已切换演示外观' : `已选择${button.textContent}场景`;
  });
});

window.addEventListener('message',event=>{if(event.data?.type==='clashmod-language'&&['en','zh'].includes(event.data.language))setWebsiteLanguage(event.data.language,true);});

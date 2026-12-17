'use strict';
const frame = document.querySelector('#demo-frame');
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

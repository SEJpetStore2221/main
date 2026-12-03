/*
 *    Copyright 2010-2026 the original author or authors.
 *
 *    Licensed under the Apache License, Version 2.0 (the "License");
 *    you may not use this file except in compliance with the License.
 *    You may obtain a copy of the License at
 *
 *       https://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 */
/* 관리자 AI 챗봇 패널 (admin/common/AdminAssistant.jsp). 질문을 POST /admin/assistant/chat 으로 보내고 답을 보여 준다.
 * 답에 나온 품목 ID(EST-숫자)는 재고 관리 상세 화면 링크로 바꾼다.
 * 대화와 열림 상태는 로그인한 관리자 계정의 것으로만 탭을 닫을 때까지 유지한다 (sessionStorage).
 * 로그아웃하거나 같은 탭에서 다른 관리자로 로그인하면 이전 대화를 지운다. */
(function () {
  'use strict';

  var root = document.getElementById('admin-assistant');
  if (!root) {
    return;
  }
  var contextPath = root.getAttribute('data-context-path') || '';
  var user = root.getAttribute('data-user') || '';
  var panel = root.querySelector('.aa-panel');
  var toggle = root.querySelector('.aa-toggle');
  var log = root.querySelector('.aa-log');
  var form = root.querySelector('.aa-form');
  var input = root.querySelector('#admin-assistant-input');
  var STORE = 'adminAssistantLog';
  var OPEN = 'adminAssistantOpen';
  var OWNER = 'adminAssistantOwner';
  var MAX_SAVED = 30;
  var busy = false;

  function forget() {
    try {
      sessionStorage.removeItem(STORE);
      sessionStorage.removeItem(OPEN);
      sessionStorage.removeItem(OWNER);
    } catch (e) {
      // 무시
    }
  }

  /* 저장된 대화가 지금 로그인한 관리자의 것이 아니면 지우고, 이 관리자의 것으로 표시한다 */
  try {
    if (sessionStorage.getItem(OWNER) !== user) {
      forget();
      sessionStorage.setItem(OWNER, user);
    }
  } catch (e) {
    // sessionStorage 를 쓸 수 없으면 대화를 저장하지 않는다
  }

  function saved() {
    try {
      return JSON.parse(sessionStorage.getItem(STORE)) || [];
    } catch (e) {
      return [];
    }
  }

  function save(entry) {
    var entries = saved();
    entries.push(entry);
    try {
      sessionStorage.setItem(STORE, JSON.stringify(entries.slice(-MAX_SAVED)));
    } catch (e) {
      // 저장하지 못해도 대화는 계속한다
    }
  }

  /* 텍스트만 넣고 EST-숫자만 링크로 만든다 (답을 HTML 로 넣지 않는다) */
  function appendText(element, text) {
    var pattern = /EST-\d+/g;
    var last = 0;
    var match;
    while ((match = pattern.exec(text)) !== null) {
      element.appendChild(document.createTextNode(text.slice(last, match.index)));
      var link = document.createElement('a');
      link.href = contextPath + '/admin/inventory/' + encodeURIComponent(match[0]);
      link.textContent = match[0];
      element.appendChild(link);
      last = match.index + match[0].length;
    }
    element.appendChild(document.createTextNode(text.slice(last)));
  }

  function show(entry) {
    var bubble = document.createElement('div');
    bubble.className = 'aa-message aa-' + entry.from;
    if (entry.from === 'bot') {
      appendText(bubble, entry.text);
      if (entry.note) {
        var note = document.createElement('small');
        note.className = 'aa-note';
        note.textContent = entry.note;
        bubble.appendChild(note);
      }
    } else {
      bubble.textContent = entry.text;
    }
    log.appendChild(bubble);
    log.scrollTop = log.scrollHeight;
    return bubble;
  }

  function setOpen(open) {
    panel.hidden = !open;
    toggle.setAttribute('aria-expanded', String(open));
    root.classList.toggle('open', open);
    try {
      sessionStorage.setItem(OPEN, open ? '1' : '0');
    } catch (e) {
      // 무시
    }
    if (open) {
      if (!log.childElementCount) {
        show({ from: 'bot', text: '안녕하세요. 재고 수량, 지금 주문해야 하는 품목, 최근 많이 팔린 상품을 물어보시면 DB 를 조회해 알려 드려요. 재고를 바꾸지는 않아요.' });
      }
      input.focus();
    }
  }

  function ask(question) {
    question = (question || '').trim();
    if (!question || busy) {
      return;
    }
    busy = true;
    var mine = { from: 'me', text: question };
    show(mine);
    save(mine);
    var waiting = show({ from: 'bot', text: '조회하는 중이에요…' });
    waiting.classList.add('aa-waiting');
    fetch(contextPath + '/admin/assistant/chat', {
      method: 'POST',
      credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json', 'X-Admin-Assistant': '1' },
      body: JSON.stringify({ message: question })
    }).then(function (response) {
      var type = response.headers.get('Content-Type') || '';
      if (type.indexOf('application/json') < 0) {
        return { reply: '관리자 로그인이 필요해요. 다시 로그인해 주세요.' };
      }
      return response.json();
    }).catch(function () {
      return { reply: '서버에 연결하지 못했어요. 잠시 후 다시 시도해 주세요.' };
    }).then(function (data) {
      log.removeChild(waiting);
      var entry = {
        from: 'bot',
        text: data && data.reply ? data.reply : '답을 받지 못했어요.',
        note: data && data.ai === false && data.reply && data.reply.indexOf('\n') >= 0 ? 'AI 없이 조회 결과를 그대로 보여 드렸어요.' : ''
      };
      show(entry);
      save(entry);
      busy = false;
    });
  }

  toggle.addEventListener('click', function () {
    setOpen(panel.hidden);
  });
  root.querySelector('.aa-close').addEventListener('click', function () {
    setOpen(false);
    toggle.focus();
  });
  form.addEventListener('submit', function (event) {
    event.preventDefault();
    var question = input.value;
    input.value = '';
    ask(question);
  });
  Array.prototype.forEach.call(root.querySelectorAll('.aa-suggestions button'), function (button) {
    button.addEventListener('click', function () {
      ask(button.textContent);
    });
  });
  document.addEventListener('keydown', function (event) {
    if (event.key === 'Escape' && !panel.hidden) {
      setOpen(false);
      toggle.focus();
    }
  });
  /* 로그아웃하면 이 관리자의 대화를 남기지 않는다 */
  Array.prototype.forEach.call(document.querySelectorAll('a[href*="/account/signoff"]'), function (link) {
    link.addEventListener('click', forget);
  });

  saved().forEach(show);
  if (sessionStorage.getItem(OPEN) === '1') {
    setOpen(true);
  }
})();

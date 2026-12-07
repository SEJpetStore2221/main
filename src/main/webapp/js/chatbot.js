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
/*
 * AI 챗봇 위젯. common/IncludeBottom.jsp 에서 모든 페이지에 포함된다.
 *
 * 대화창 하나만 있다. 모든 질문은 POST /chatbot/chat 으로 보내고,
 * 서버(ChatIntentClassifier)가 질문 내용을 보고 상품 상담 / 퀴즈 안내 / 구매자 후기 질문 / 가격·남은 수량 / 키우는 법·먹이·특징·병 중 하나로 보낸다.
 * 후기/가격 질문 대상이 되도록 현재 보고 있는 상품 페이지의 productId 를 함께 보낸다.
 * 가격/남은 수량 질문이면 품목마다 [장바구니 담기] 버튼을 그리고, 누르면 POST /chatbot/cart 로 실제 장바구니(세션)에 담는다.
 *
 * 후기 질문이면 후기를 상자로 최대 3개 그리고(긴 내용은 몇 줄 뒤 "…"로 줄임), 더 있으면 [후기 더 보기] 버튼(상품 페이지 링크)을 그린다.
 * 답이 오면 사용자가 한 질문이 대화창 맨 위에 오도록 스크롤해서, 긴 답도 처음부터 읽을 수 있게 한다.
 *
 * 열림 여부/대화 내용은 sessionStorage 에 저장한다.
 * → 추천 상품 링크로 페이지가 바뀌어도 챗봇이 열린 채로 대화가 이어진다. 브라우저 탭을 닫으면 지워진다.
 *
 * 챗봇이 열린 상태에서 사용자가 페이지(챗봇 바깥)를 클릭/스크롤/키 입력하면 챗봇이 살짝 작아지고,
 * 마우스를 챗봇 위에 올리거나 챗봇에서 키보드를 쓰면 원래 크기로 돌아온다.
 *
 * 한글 문구는 JSP 인코딩 문제를 피하려고 이 파일에만 둔다.
 * HtmlUnit 통합 테스트 호환을 위해 ES5 문법 + XMLHttpRequest 만 사용.
 */
(function () {
  'use strict';

  var script = document.currentScript || document.getElementById('jps-chatbot-script');
  var contextPath = (script && script.getAttribute('data-context-path')) || '';

  /**
   * 화면에 보이는 정해진 문구는 모두 여기에 둔다 (서버가 보내는 답변 문구는 ChatbotMessages.java).
   * 인사말과 연결 오류 문구는 서버가 응답하지 못할 때도 보여야 해서 브라우저 쪽에 둔다.
   */
  var MESSAGES = {
    greeting: '안녕하세요! JPetStore AI 상담봇이에요. 🦜\n'
      + '원하는 반려동물의 특징을 말해 주시면 어울리는 상품을 찾아드릴게요.\n'
      + '"새 사고 싶어", "푸들 가격 얼마야?", "골든 리트리버 잘 걸리는 병은?", "장바구니에 뭐 담았어?"처럼 물어보셔도 돼요.',
    title: '🦜 JPetStore AI 챗봇',
    dialogLabel: 'JPetStore AI 챗봇',
    closeLabel: '챗봇 닫기',
    openToggleLabel: 'AI 챗봇 열기',
    closeToggleLabel: 'AI 챗봇 닫기',
    placeholder: '궁금한 점을 물어보세요',
    inputLabel: '챗봇에게 질문하기',
    send: '전송',
    price: '가격 ',
    stock: '남은 수량 ',
    animalUnit: '마리',
    soldOut: '품절',
    addToCart: '장바구니 담기',
    cartLink: '장바구니 보기 →',
    cartFailed: '장바구니에 담지 못했어요. 잠시 후 다시 시도해 주세요.',
    starLabel: '별점 ',
    noReply: '응답을 받지 못했어요. 잠시 후 다시 시도해 주세요.',
    tooMany: '질문 속도가 너무 빨라요. 1분 후 다시 질문해 주세요.',
    offline: '서버에 연결하지 못했어요. 인터넷 연결을 확인하고 잠시 후 다시 질문해 주세요.',
    serverDown: '챗봇 서버가 잠시 응답하지 않아요 (재시작 중일 수 있어요). 잠시 후 다시 질문해 주세요.',
    // 상태 코드나 내부 오류 내용은 보여주지 않는다
    httpError: '답변을 준비하다 문제가 생겼어요. 잠시 후 다시 질문해 주세요.'
  };

  var STORAGE_KEY = 'jps-chatbot-state-v2';
  /** 지금 로그인한 사용자 (로그아웃 상태면 빈 문자열). 대화 기록의 주인을 가리는 데만 쓰고, 이름 그대로 저장하지는 않는다. */
  var currentUser = (script && script.getAttribute('data-user')) || '';
  /** 보관할 최대 메시지 수. */
  var MAX_HISTORY = 100;

  /** { open: boolean, history: [{role, text, products}] } */
  var state = loadState();

  function loadState() {
    var saved = null;
    try {
      saved = JSON.parse(window.sessionStorage.getItem(STORAGE_KEY));
    } catch (e) {
      saved = null;
    }
    if (!saved || typeof saved !== 'object') {
      saved = {};
    }
    if (!(saved.history instanceof Array)) {
      saved.history = [];
    }
    delete saved.mode; // 이전 버전(기능 버튼)의 입력 모드 값은 쓰지 않는다
    // 로그인/로그아웃으로 사용자가 바뀌면 이전 사람의 대화(주문 내역, 계정 정보 등)를 지운다
    var owner = ownerKey(currentUser);
    if (saved.owner !== owner) {
      saved.history = [];
      saved.owner = owner;
      try {
        window.sessionStorage.setItem(STORAGE_KEY, JSON.stringify(saved));
      } catch (e) {
        // 저장소를 쓸 수 없으면 지울 것도 없다
      }
    }
    return saved;
  }

  /** 사용자 이름을 그대로 남기지 않도록 짧은 해시로 바꾼다 (비교용). */
  function ownerKey(user) {
    if (!user) {
      return 'anonymous';
    }
    var hash = 5381;
    for (var i = 0; i < user.length; i++) {
      hash = ((hash * 33) ^ user.charCodeAt(i)) >>> 0;
    }
    return 'u' + hash.toString(36);
  }

  function saveState() {
    try {
      window.sessionStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch (e) {
      // 저장소를 쓸 수 없는 환경(사생활 보호 모드 등)에서는 현재 페이지에서만 유지
    }
  }

  function el(tag, className, text) {
    var node = document.createElement(tag);
    if (className) {
      node.className = className;
    }
    if (text !== undefined) {
      node.textContent = text;
    }
    return node;
  }

  /** classList.toggle(name, force) 를 지원하지 않는 환경 대비. */
  function setClass(node, name, on) {
    if (on) {
      node.classList.add(name);
    } else {
      node.classList.remove(name);
    }
  }

  function request(method, path, body, callback) {
    var xhr = new XMLHttpRequest();
    xhr.open(method, contextPath + path, true);
    xhr.setRequestHeader('Content-Type', 'application/json');
    xhr.onreadystatechange = function () {
      if (xhr.readyState !== 4) {
        return;
      }
      var data = null;
      try {
        data = JSON.parse(xhr.responseText);
      } catch (e) {
        data = null;
      }
      if (!data || typeof data.reply !== 'string') {
        // 서버가 JSON 답을 주지 못한 경우 (꺼짐/재시작 중, 네트워크 끊김 등): 상태 코드로 이유를 알려준다
        data = { reply: errorText(xhr.status) };
      }
      callback(xhr.status >= 200 && xhr.status < 300, data);
    };
    xhr.send(body ? JSON.stringify(body) : null);
  }

  /** JSON 답이 없을 때 보여줄 안내. */
  function errorText(status) {
    if (status === 429) {
      return MESSAGES.tooMany;
    }
    if (status === 0) {
      return MESSAGES.offline;
    }
    if (status === 404 || status === 502 || status === 503 || status === 504) {
      return MESSAGES.serverDown;
    }
    return MESSAGES.httpError;
  }

  /** 현재 상품 페이지라면 productId 를 넘겨 후기 질문 대상을 정한다. */
  function currentProductId() {
    var match = /[?&]productId=([^&]+)/.exec(window.location.search);
    return match ? decodeURIComponent(match[1]) : null;
  }

  function init() {
    var root = el('div');
    root.id = 'jps-chatbot';

    // ---- 패널 ----
    var panel = el('div', 'cb-panel');
    panel.setAttribute('role', 'dialog');
    panel.setAttribute('aria-label', MESSAGES.dialogLabel);

    var header = el('div', 'cb-header');
    header.appendChild(el('span', 'cb-title', MESSAGES.title));
    var close = el('button', 'cb-close', '×');
    close.type = 'button';
    close.setAttribute('aria-label', MESSAGES.closeLabel);
    header.appendChild(close);
    panel.appendChild(header);

    var list = el('div', 'cb-messages');
    panel.appendChild(list);

    // ---- 입력창 ----
    var form = el('form', 'cb-form');
    var input = el('input');
    input.type = 'text';
    input.maxLength = 500;
    input.placeholder = MESSAGES.placeholder;
    input.setAttribute('aria-label', MESSAGES.inputLabel);
    var send = el('button', 'cb-send', MESSAGES.send);
    send.type = 'submit';
    form.appendChild(input);
    form.appendChild(send);
    panel.appendChild(form);

    // ---- 여는 버튼 (앵무새) ----
    var toggle = el('button', 'cb-toggle', '🦜');
    toggle.type = 'button';

    root.appendChild(panel);
    root.appendChild(toggle);
    document.body.appendChild(root);

    // ---- 메시지 ----
    /** 가격 표시 (예: 18.5 → "$18.50"). */
    function formatPrice(value) {
      var n = Number(value);
      return isNaN(n) ? '' : '$' + n.toFixed(2);
    }

    /** 10000 → "10,000". */
    function formatCount(value) {
      return String(value).replace(/\B(?=(\d{3})+(?!\d))/g, ',');
    }

    /** 가격/남은 수량 품목 한 줄 + [장바구니 담기] 버튼. */
    function renderItem(container, item) {
      var row = el('div', 'cb-item');
      var info = el('div', 'cb-item-info');
      var name = el('a', 'cb-item-name', item.productName + (item.description ? ' · ' + item.description : ''));
      name.href = contextPath + '/catalog/viewItem?itemId=' + encodeURIComponent(item.itemId);
      info.appendChild(name);
      info.appendChild(el('div', 'cb-item-meta',
        MESSAGES.price + formatPrice(item.listPrice) + ' · '
          + (item.quantity > 0 ? MESSAGES.stock + formatCount(item.quantity) + MESSAGES.animalUnit : MESSAGES.soldOut)));
      row.appendChild(info);

      var add = el('button', 'cb-add', item.quantity > 0 ? MESSAGES.addToCart : MESSAGES.soldOut);
      add.type = 'button';
      add.disabled = !(item.quantity > 0);
      add.onclick = function () {
        add.disabled = true;
        request('POST', '/chatbot/cart', { itemId: item.itemId }, function (ok, data) {
          add.disabled = false;
          var text = data && data.reply ? data.reply : MESSAGES.cartFailed;
          addMessage({ role: ok ? 'bot' : 'error', text: text, cartLink: ok });
        });
      };
      row.appendChild(add);
      container.appendChild(row);
    }

    /** 후기 상자들. 작성자는 서버가 보내지 않는다. 내용은 textContent 로만 넣는다 (후기 속 HTML 이 실행되지 않게). */
    function renderReviews(msg, reviews) {
      var box = el('div', 'cb-reviews');
      for (var i = 0; i < reviews.length; i++) {
        var r = reviews[i];
        if (!r || typeof r.content !== 'string') {
          continue;
        }
        var star = Math.max(0, Math.min(5, parseInt(r.star, 10) || 0));
        var card = el('div', 'cb-review');
        var head = el('div', 'cb-review-head');
        var stars = el('span', 'cb-review-star', new Array(star + 1).join('★') + new Array(6 - star).join('☆'));
        stars.setAttribute('aria-label', MESSAGES.starLabel + star);
        head.appendChild(stars);
        head.appendChild(el('span', 'cb-review-meta',
          (r.productName ? ' ' + r.productName : '') + (r.date ? ' · ' + r.date : '')));
        card.appendChild(head);
        card.appendChild(el('div', 'cb-review-content', r.content));
        box.appendChild(card);
      }
      if (box.childNodes.length) {
        msg.appendChild(box);
        setClass(msg, 'cb-has-reviews', true);
      }
    }

    /** 답변 아래 링크. "/..." 는 이 사이트 주소, 그 밖에는 https 외부 주소(출처)만 새 탭으로 연다. 다른 형식(javascript: 등)은 그리지 않는다. */
    function renderLinks(msg, links) {
      var box = null;
      for (var i = 0; i < links.length; i++) {
        var l = links[i];
        var url = l && typeof l.url === 'string' ? l.url : '';
        var href;
        if (/^\/(?!\/)/.test(url)) {
          href = contextPath + url;
        } else if (/^https:\/\//i.test(url)) {
          href = url;
        } else {
          continue;
        }
        if (!box) {
          box = el('div', 'cb-links');
          msg.appendChild(box);
        }
        // 후기 답변의 사이트 안 링크([후기 더 보기], [내 페이지로 가기])는 버튼 모양으로
        var className = /^https:/i.test(href) ? 'cb-link cb-source'
          : msg.classList.contains('cb-has-reviews') ? 'cb-link cb-more' : 'cb-link';
        var a = el('a', className, l.label);
        a.href = href;
        if (/^https:/i.test(href)) {
          a.target = '_blank';
          a.rel = 'noopener noreferrer';
        }
        box.appendChild(a);
      }
    }

    /** 답변 아래 버튼 (예: [푸들 키우는 법·특징 보기]). 누르면 버튼의 질문을 사용자가 입력한 것처럼 보낸다. */
    function renderActions(msg, actions) {
      var box = el('div', 'cb-actions');
      for (var i = 0; i < actions.length; i++) {
        (function (action) {
          if (!action || typeof action.message !== 'string' || !action.message) {
            return;
          }
          var button = el('button', 'cb-action', action.label || action.message);
          button.type = 'button';
          button.onclick = function () {
            ask(action.message);
          };
          box.appendChild(button);
        })(actions[i]);
      }
      if (box.childNodes.length) {
        msg.appendChild(box);
      }
    }

    /** 화면에만 그린다 (인사말, 저장된 대화 복원용). m = {role, text, products, items, reviews, links, actions, cartLink} */
    function renderMessage(m) {
      var msg = el('div', 'cb-msg ' + m.role, m.text);
      var products = m.products;
      if (products && products.length) {
        for (var i = 0; i < products.length; i++) {
          var p = products[i];
          var link = el('a', null, p.name + ' (' + p.categoryId + ')');
          link.href = contextPath + '/catalog/viewProduct?productId=' + encodeURIComponent(p.productId);
          msg.appendChild(document.createElement('br'));
          msg.appendChild(document.createTextNode('• '));
          msg.appendChild(link);
        }
      }
      if (m.items && m.items.length) {
        var items = el('div', 'cb-items');
        for (var j = 0; j < m.items.length; j++) {
          renderItem(items, m.items[j]);
        }
        msg.appendChild(items);
      }
      if (m.reviews && m.reviews.length) {
        renderReviews(msg, m.reviews);
      }
      if (m.links && m.links.length) {
        renderLinks(msg, m.links);
      }
      if (m.actions && m.actions.length) {
        renderActions(msg, m.actions);
      }
      if (m.cartLink) {
        var cart = el('a', 'cb-cart-link', MESSAGES.cartLink);
        cart.href = contextPath + '/cart';
        msg.appendChild(document.createElement('br'));
        msg.appendChild(cart);
      }
      list.appendChild(msg);
      if (m.role === 'user') {
        lastQuestion = msg;
      }
      scrollToBottom();
      return msg;
    }

    /** 화면에 그리고 대화 기록에도 저장한다. */
    function addMessage(m) {
      var msg = renderMessage(m);
      state.history.push({ role: m.role, text: m.text, products: m.products || null, items: m.items || null,
        reviews: m.reviews || null, links: m.links || null, actions: m.actions || null, cartLink: m.cartLink === true });
      if (state.history.length > MAX_HISTORY) {
        state.history.splice(0, state.history.length - MAX_HISTORY);
      }
      saveState();
      return msg;
    }

    function handleReply(ok, data) {
      var text = data && data.reply ? data.reply : MESSAGES.noReply;
      addMessage({ role: ok ? 'bot' : 'error', text: text, products: ok && data ? data.products : null,
        items: ok && data ? data.items : null, reviews: ok && data ? data.reviews : null,
        links: ok && data ? data.links : null, actions: ok && data ? data.actions : null });
    }

    /** 가장 최근에 한 질문 (답이 오면 이 질문이 맨 위에 오도록 스크롤). */
    var lastQuestion = null;

    function scrollToBottom() {
      list.scrollTop = list.scrollHeight;
    }

    /** 질문이 대화창 맨 위에 오도록 스크롤한다. 답이 짧으면 끝까지만 내려간다. */
    function scrollToQuestion() {
      if (!lastQuestion) {
        scrollToBottom();
        return;
      }
      list.scrollTop = Math.max(0, lastQuestion.offsetTop - 8); // .cb-messages 가 position: relative 라 offsetTop 은 목록 기준
    }

    /** 질문 하나를 보낸다 (입력창, 답변 아래 버튼 공용). 답을 기다리는 동안에는 새 질문을 받지 않는다. */
    function ask(text) {
      if (!text || send.disabled) {
        return;
      }
      addMessage({ role: 'user', text: text });
      send.disabled = true;
      request('POST', '/chatbot/chat', { message: text, productId: currentProductId() }, function (ok, data) {
        handleReply(ok, data);
        scrollToQuestion();
        send.disabled = false;
        input.focus();
      });
    }

    form.onsubmit = function (event) {
      event.preventDefault();
      var text = input.value.replace(/^\s+|\s+$/g, '');
      if (!text || send.disabled) {
        return;
      }
      input.value = '';
      ask(text);
    };

    // ---- 열기/닫기 ----
    /** 닫았다 열어도 대화는 DOM 과 저장소에 그대로 남는다. 열림 여부만 저장. */
    function setOpen(open) {
      setClass(root, 'open', open);
      setClass(root, 'cb-shrunk', false);
      toggle.setAttribute('aria-label', open ? MESSAGES.closeToggleLabel : MESSAGES.openToggleLabel);
      toggle.setAttribute('aria-expanded', open ? 'true' : 'false');
      state.open = open;
      saveState();
      if (open) {
        scrollToQuestion();
      }
    }

    toggle.onclick = function () {
      setOpen(!root.classList.contains('open'));
    };
    close.onclick = function () {
      setOpen(false);
    };

    // ---- 페이지 사용 시 살짝 작아지기 ----
    function isInside(target) {
      return target && target.nodeType === 1 ? root.contains(target) : false;
    }

    function shrink(event) {
      if (root.classList.contains('open') && !isInside(event.target)) {
        setClass(root, 'cb-shrunk', true);
      }
    }

    function restore() {
      setClass(root, 'cb-shrunk', false);
    }

    document.addEventListener('mousedown', shrink, true);
    document.addEventListener('touchstart', shrink, true);
    document.addEventListener('wheel', shrink, true);
    document.addEventListener('keydown', shrink, true);
    // 페이지 자체 스크롤만 (대화 목록 스크롤은 window 로 전파되지 않음)
    window.addEventListener('scroll', function () {
      shrink({ target: document.body });
    });

    root.addEventListener('mouseenter', restore);
    root.addEventListener('focusin', restore);
    root.addEventListener('keydown', restore);

    // ---- 초기 화면 ----
    renderMessage({ role: 'bot', text: MESSAGES.greeting });
    for (var i = 0; i < state.history.length; i++) {
      renderMessage(state.history[i]);
    }
    // 이전 페이지에서의 상태 복원 (추천 상품 링크를 눌러 이동해도 열린 채로 유지)
    setOpen(state.open === true);
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();

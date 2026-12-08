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
package org.mybatis.jpetstore.web.controllers;

import java.util.Map;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

import org.mybatis.jpetstore.service.chatbot.AdminAssistantService;
import org.mybatis.jpetstore.service.chatbot.AdminAssistantService.AdminAssistantReply;
import org.mybatis.jpetstore.service.chatbot.ChatInputGuard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 관리자 챗봇 JSON API. 화면은 webapp/js/admin-assistant.js (관리자 화면 우하단 패널).
 * <p>
 * /admin/** 라서 AdminAccessInterceptor 가 관리자만 들여보낸다. 조회만 하는 API 지만, 다른 사이트가 관리자 브라우저로 AI 호출을 일으키지 못하게 화면이 붙이는
 * {@value #HEADER} 헤더가 있는 요청만 받는다 (다른 사이트는 CORS 때문에 이 헤더를 붙일 수 없다).
 */
@RestController
@RequestMapping("/admin/assistant")
public class AdminAssistantController {

  static final String HEADER = "X-Admin-Assistant";

  /** 규칙·설정을 바꾸려는 질문을 막을 때 답. 고객 챗봇 문구("반려동물이나 상품에 대해")는 관리자 화면에 맞지 않는다. */
  static final String INJECTION_REPLY = "챗봇의 규칙이나 설정을 바꾸려는 요청에는 답할 수 없어요. 재고나 판매 현황을 물어봐 주세요.";

  private static final Logger log = LoggerFactory.getLogger(AdminAssistantController.class);

  private final AdminAssistantService assistantService;
  private final ChatInputGuard inputGuard;

  public AdminAssistantController(AdminAssistantService assistantService, ChatInputGuard inputGuard) {
    this.assistantService = assistantService;
    this.inputGuard = inputGuard;
  }

  @PostMapping("/chat")
  public ResponseEntity<AdminAssistantReply> chat(@RequestHeader(value = HEADER, required = false) String header,
      @RequestBody Map<String, String> request, HttpSession session, HttpServletRequest httpRequest) {
    if (!"1".equals(header)) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new AdminAssistantReply("잘못된 요청입니다.", false));
    }
    if (!inputGuard.allowRequest(session, httpRequest.getRemoteAddr())) {
      return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
          .body(new AdminAssistantReply(ChatInputGuard.TOO_MANY_REPLY, false));
    }
    String message = request.get("message");
    if (message == null || message.isBlank()) {
      return ResponseEntity.badRequest().body(new AdminAssistantReply("질문을 입력해 주세요.", false));
    }
    String reason = inputGuard.check(message);
    if (reason != null) {
      // 줄바꿈을 지워 로그 위조(가짜 로그 줄 끼워 넣기)를 막는다
      String excerpt = (message.length() > 80 ? message.substring(0, 80) + "..." : message).replaceAll("[\\r\\n\\t]",
          " ");
      log.warn("Admin assistant input blocked: {}", excerpt);
      String reply = ChatInputGuard.INJECTION_REPLY.equals(reason) ? INJECTION_REPLY : reason;
      return ResponseEntity.badRequest().body(new AdminAssistantReply(reply, false));
    }
    return ResponseEntity.ok(assistantService.answer(message));
  }

}

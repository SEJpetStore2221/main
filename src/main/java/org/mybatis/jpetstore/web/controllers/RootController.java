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

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 홈페이지: 사이트 주소(/jpetstore/)로 들어오면 주소를 바꾸지 않고 바로 상품 메인 화면을 보여준다. 예전 주소 /catalog 도 그대로 쓸 수 있다.
 */
@Controller
public class RootController {

  @GetMapping("/")
  public String home() {
    return "catalog/Main";
  }
}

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
package org.mybatis.jpetstore.service.chatbot;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import org.mybatis.jpetstore.domain.Product;

/**
 * 상품의 한국어 이름. 상품 데이터는 영어라 "푸들"처럼 한국어 이름으로 물으면 임베딩 검색이 잘 못 찾는다.
 * <ul>
 * <li>임베딩 원문에 한국어 이름을 함께 넣어 검색 정확도를 높이고</li>
 * <li>가격/남은 수량 질문은 상품 이름(한국어/영어)이 들어 있으면 API 호출 없이 바로 그 상품을 쓴다</li>
 * </ul>
 * 상품이 추가되면 여기에 이름을 넣어 주면 된다 (없어도 임베딩 검색으로 동작).
 */
final class KoreanProductNames {

  private static final Map<String, List<String>> NAMES = new LinkedHashMap<>();

  static {
    NAMES.put("AV-CB-01", List.of("아마존앵무새", "앵무새"));
    NAMES.put("AV-SB-02", List.of("핀치"));
    NAMES.put("FI-FW-01", List.of("비단잉어", "코이", "잉어"));
    NAMES.put("FI-FW-02", List.of("금붕어"));
    NAMES.put("FI-SW-01", List.of("엔젤피시", "엔젤피쉬"));
    NAMES.put("FI-SW-02", List.of("타이거상어", "뱀상어", "상어"));
    NAMES.put("FL-DLH-02", List.of("페르시안", "페르시아고양이"));
    NAMES.put("FL-DSH-01", List.of("맹크스", "맹크스고양이"));
    NAMES.put("K9-BD-01", List.of("불독", "불도그"));
    NAMES.put("K9-CW-01", List.of("치와와"));
    NAMES.put("K9-DL-01", List.of("달마시안", "달마티안"));
    NAMES.put("K9-PO-02", List.of("푸들"));
    NAMES.put("K9-RT-01", List.of("골든리트리버", "골든"));
    NAMES.put("K9-RT-02", List.of("래브라도리트리버", "래브라도", "라브라도"));
    NAMES.put("RP-LI-02", List.of("이구아나"));
    NAMES.put("RP-SN-01", List.of("방울뱀"));
  }

  /** 동물 종류 (DB 카테고리) → 답변에 쓰는 이름. */
  static final Map<String, String> CATEGORY_LABELS = Map.of("BIRDS", "새", "DOGS", "강아지", "CATS", "고양이", "FISH", "물고기",
      "REPTILES", "파충류");

  /**
   * 동물 종류를 가리키는 말. "새", "개", "뱀"처럼 한 글자는 다른 낱말 안에 흔히 들어 있어서("새로운", "3개", "방울뱀") 앞뒤가 한글 낱말로 이어지지 않을 때(조사는 허용)만 인정한다.
   */
  private static final Map<String, Pattern> CATEGORY_PATTERNS = new LinkedHashMap<>();

  static {
    String particle = "(?:을|를|이|가|은|는|도|랑|이랑|하고|만|요|야|좀|들|한|한마리|두마리)?";
    String alone = "(?<![가-힣0-9])%s" + particle + "(?![가-힣])";
    CATEGORY_PATTERNS.put("BIRDS", Pattern.compile(String.format(alone, "새") + "|조류|애완조|반려조|bird"));
    CATEGORY_PATTERNS.put("DOGS", Pattern.compile(String.format(alone, "개") + "|강아지|반려견|댕댕이|멍멍이|dog|puppy"));
    CATEGORY_PATTERNS.put("CATS", Pattern.compile("고양이|냥이|반려묘|cat|kitten"));
    CATEGORY_PATTERNS.put("FISH", Pattern.compile("물고기|관상어|열대어|어항|fish"));
    CATEGORY_PATTERNS.put("REPTILES", Pattern.compile(String.format(alone, "뱀") + "|파충류|도마뱀|reptile"));
  }

  private KoreanProductNames() {
  }

  /** 질문에 나온 동물 종류 (DB 카테고리 ID). "새 사고 싶어" → [BIRDS]. */
  static List<String> findMentionedCategories(String question) {
    List<String> found = new ArrayList<>();
    if (question == null) {
      return found;
    }
    // "화장실 몇 개", "두 개"의 '개'는 강아지가 아니다
    String text = question.toLowerCase(Locale.ROOT).replaceAll("(몇|한|두|세|네|여러|[0-9]+)\\s*개", " ");
    for (Map.Entry<String, Pattern> entry : CATEGORY_PATTERNS.entrySet()) {
      if (entry.getValue().matcher(text).find()) {
        found.add(entry.getKey());
      }
    }
    return found;
  }

  /** 질문에 상품의 한국어 이름("푸들", "금붕어" 등)이 하나라도 있는지 (DB 조회 없음). */
  static boolean mentionsKoreanName(String question) {
    if (question == null) {
      return false;
    }
    String normalized = normalize(question);
    for (List<String> names : NAMES.values()) {
      for (String name : names) {
        if (normalized.contains(name)) {
          return true;
        }
      }
    }
    return normalized.contains("리트리버");
  }

  /** 한국어 이름으로만 찾은 상품 ID (DB 조회 없음). "불독 퀴즈"처럼 상품 목록 없이 동물을 알아야 할 때. */
  static List<String> findMentionedByKoreanName(String question) {
    Map<String, String> noEnglishNames = new LinkedHashMap<>();
    for (String productId : NAMES.keySet()) {
      noEnglishNames.put(productId, null);
    }
    return findMentioned(question, noEnglishNames);
  }

  /** 한국어 이름 목록 (없으면 빈 목록). */
  static List<String> namesListOf(String productId) {
    return NAMES.getOrDefault(productId, List.of());
  }

  /** 임베딩 원문에 넣을 한국어 이름 ("푸들", 없으면 빈 문자열). */
  static String namesOf(String productId) {
    List<String> names = NAMES.get(productId);
    return names == null ? "" : String.join(", ", names);
  }

  /** productId → 상품 (DB 에서 읽은 순서 그대로). */
  static Map<String, Product> productsById(List<Product> products) {
    Map<String, Product> byId = new LinkedHashMap<>();
    for (Product product : products) {
      byId.put(product.getProductId(), product);
    }
    return byId;
  }

  /** productId → 영어 상품명. {@link #findMentioned(String, Map)} 에 넘긴다. */
  static Map<String, String> englishNamesOf(Collection<Product> products) {
    Map<String, String> names = new LinkedHashMap<>();
    for (Product product : products) {
      names.put(product.getProductId(), product.getName());
    }
    return names;
  }

  /**
   * 질문에 이름이 들어 있는 상품 ID 목록 (공백/대소문자 무시). 그냥 "리트리버"처럼 여러 상품에 걸리는 말은 모두 돌려준다 ("골든 리트리버"는 골든만).
   *
   * @param englishNames
   *          productId → 영어 상품명 (DB 기준)
   */
  static List<String> findMentioned(String question, Map<String, String> englishNames) {
    List<String> found = new ArrayList<>();
    if (question == null) {
      return found;
    }
    String normalized = normalize(question);
    for (Map.Entry<String, String> entry : englishNames.entrySet()) {
      String productId = entry.getKey();
      boolean mentioned = entry.getValue() != null && normalized.contains(normalize(entry.getValue()));
      for (String name : NAMES.getOrDefault(productId, List.of())) {
        mentioned |= normalized.contains(name);
      }
      if (mentioned) {
        found.add(productId);
      }
    }
    // "골든 리트리버"처럼 어느 리트리버인지 말했으면 그것만, 그냥 "리트리버"면 둘 다
    boolean specificRetriever = false;
    for (String productId : found) {
      specificRetriever |= productId.startsWith("K9-RT-");
    }
    if (!specificRetriever && normalized.contains("리트리버")) {
      for (String productId : englishNames.keySet()) {
        if (productId.startsWith("K9-RT-")) {
          found.add(productId);
        }
      }
    }
    return found;
  }

  private static String normalize(String text) {
    return text.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
  }

}

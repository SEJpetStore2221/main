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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.mybatis.jpetstore.domain.Product;
import org.mybatis.jpetstore.domain.ProductMatch;
import org.mybatis.jpetstore.mapper.ProductEmbeddingMapper;
import org.springframework.stereotype.Service;

/**
 * 동물 종류별 키우는 법 / 먹이 / 특징 / 잘 걸리는 병 질문에 답한다 ({@link PetCareGuide} 의 정보, 출처 링크 포함).
 * <p>
 * 어떤 동물인지는 질문 속 상품 이름(한국어/영어)으로 찾고, 없으면 "이 아이"처럼 지금 보는 상품을 가리킬 때만 그 상품을 쓴다. 동물을 특정하지 못하면 null 을 돌려주고, 호출하는 쪽이 일반 상품
 * 추천으로 넘긴다 (예: "키우기 쉬운 동물 추천해줘").
 */
@Service
public class PetCareService {

  enum Topic {
    CARE("키우는 법"), FOOD("먹이"), TRAITS("특징"), HEALTH("잘 걸리는 병");

    final String label;

    Topic(String label) {
      this.label = label;
    }
  }

  private static final Map<Topic, List<String>> TOPIC_KEYWORDS = new LinkedHashMap<>();

  static {
    TOPIC_KEYWORDS.put(Topic.CARE,
        List.of("키우", "키울", "기르", "사육", "돌보", "돌봄", "관리", "환경", "수조", "어항", "케이지", "산책", "운동", "미용", "빗질", "care"));
    TOPIC_KEYWORDS.put(Topic.FOOD, List.of("먹이", "사료", "밥", "먹", "식단", "간식", "영양", "food", "diet", "eat"));
    TOPIC_KEYWORDS.put(Topic.TRAITS, List.of("특징", "성격", "습성", "수명", "몇살", "오래살", "얼마나살", "크기", "성질", "어떤동물", "어떤애"));
    TOPIC_KEYWORDS.put(Topic.HEALTH, List.of("병", "질환", "유전", "건강", "아프", "걸리", "증상", "disease", "health"));
  }

  /** 의도 분류에 쓰는 키워드 (네 주제의 키워드 전부). */
  static final List<String> INTENT_KEYWORDS;

  static {
    List<String> keywords = new ArrayList<>();
    for (List<String> list : TOPIC_KEYWORDS.values()) {
      keywords.addAll(list);
    }
    INTENT_KEYWORDS = List.copyOf(keywords);
  }

  private final ProductEmbeddingMapper productEmbeddingMapper;
  private final ClaudeAnswerWriter answerWriter;

  public PetCareService(ProductEmbeddingMapper productEmbeddingMapper, ClaudeAnswerWriter answerWriter) {
    this.productEmbeddingMapper = productEmbeddingMapper;
    this.answerWriter = answerWriter;
  }

  /** 동물을 특정하지 못했으면 null. */
  public ChatReply answer(String question, String currentProductId) {
    if (question == null || question.isBlank()) {
      return null;
    }
    Map<String, Product> products = new LinkedHashMap<>();
    Map<String, String> names = new LinkedHashMap<>();
    for (Product product : productEmbeddingMapper.getAllProducts()) {
      products.put(product.getProductId(), product);
      names.put(product.getProductId(), product.getName());
    }
    List<String> productIds = new ArrayList<>(KoreanProductNames.findMentioned(question, names));
    if (productIds.isEmpty() && currentProductId != null && ChatbotService.refersToCurrentProduct(question)) {
      productIds.add(currentProductId);
    }

    List<Topic> topics = topicsOf(question);
    StringBuilder reply = new StringBuilder();
    StringBuilder reference = new StringBuilder();
    List<ProductMatch> productLinks = new ArrayList<>();
    List<ChatLink> sources = new ArrayList<>();
    for (String productId : productIds) {
      PetCareGuide.Entry entry = PetCareGuide.of(productId);
      if (entry == null) {
        continue;
      }
      if (reply.length() > 0) {
        reply.append("\n\n");
      }
      reply.append('[').append(entry.name).append(']');
      PetFoodSafety.Group group = PetFoodSafety.groupOfProduct(productId);
      String toxic = group == null ? null : PetFoodSafety.toxicSummary(group);
      for (Topic topic : topics) {
        reply.append("\n• ").append(topic.label).append(": ").append(textOf(entry, topic));
        if (topic == Topic.FOOD && toxic != null) {
          reply.append("\n• ").append(toxic);
        }
      }
      // Claude 에게는 네 주제를 모두 넘겨 "산책은 몇 번?"처럼 세부 질문에도 답할 수 있게 한다
      reference.append("[").append(entry.name).append("]\n");
      for (Topic topic : Topic.values()) {
        reference.append(topic.label).append(": ").append(textOf(entry, topic)).append('\n');
      }
      if (toxic != null) {
        reference.append(toxic).append('\n');
      }
      if (group != null && topics.contains(Topic.FOOD)) {
        sources.addAll(PetFoodSafety.sourcesOf(group));
      }
      Product product = products.get(productId);
      if (product != null) {
        ProductMatch match = new ProductMatch();
        match.setProductId(productId);
        match.setCategoryId(product.getCategoryId());
        match.setName(product.getName());
        productLinks.add(match);
      }
      sources.addAll(entry.sources);
    }
    if (reply.length() == 0) {
      return null;
    }
    // 답변 문장은 Claude 가 위 정보만 근거로 질문에 맞게 쓴다. 쓸 수 없으면 정리한 정보를 그대로 보여준다
    String answer = answerWriter == null ? reply.toString()
        : answerWriter.write(asksWhy(question) ? ClaudeAnswerWriter.Task.CARE_REASON : ClaudeAnswerWriter.Task.CARE,
            question, reference.toString()).orElse(reply.toString());
    if (ClaudeAnswerWriter.isOffTopic(answer)) {
      // 동물 이름이 나온 질문이라 보통 일어나지 않지만, Claude 가 관계없다고 보면 정리한 정보를 그대로 보여준다
      answer = reply.toString();
    }
    // 동물을 해치거나 불법인 질문 ("강아지 수면제 먹이면 조용해져?"): 상품 링크, 출처, 안내 문구 없이 답만
    if (ClaudeAnswerWriter.isSafety(answer)) {
      return SupportAnswers.safety(answer);
    }
    return new ChatReply("ok", answer + "\n\n" + ChatbotMessages.CARE_DISCLAIMER, productLinks, null, sources);
  }

  /**
   * 사람 음식 / 위험한 음식 질문 ("강아지 포도 먹여도 돼?", "고양이가 초콜릿 먹었어"). 동물 이름(품목, 종류)으로 대상을 찾고, 없으면 "이 아이"처럼 지금 보는 상품을 가리킬 때만 그 상품을
   * 쓴다. 동물을 모르면 여러 동물에게 공통으로 위험한 음식을 알려주고 어떤 동물인지 묻는다.
   */
  public ChatReply answerFoodSafety(String question, String currentProductId) {
    String animalText = PetFoodSafety.withoutFoodWords(question);
    Map<String, String> names = new LinkedHashMap<>();
    for (Product product : productEmbeddingMapper.getAllProducts()) {
      names.put(product.getProductId(), product.getName());
    }
    List<String> productIds = new ArrayList<>(KoreanProductNames.findMentioned(animalText, names));
    if (productIds.isEmpty() && currentProductId != null && ChatbotService.refersToCurrentProduct(question)) {
      productIds.add(currentProductId);
    }
    List<PetFoodSafety.Target> targets = new ArrayList<>();
    java.util.Set<PetFoodSafety.Group> covered = java.util.EnumSet.noneOf(PetFoodSafety.Group.class);
    for (String productId : productIds) {
      PetFoodSafety.Target target = PetFoodSafety.Target.ofProduct(productId);
      if (target != null) {
        targets.add(target);
        covered.add(target.group);
      }
    }
    // "강아지 포도 먹여도 돼?"처럼 종류만 말했으면 종류 전체 기준으로 (품목을 말한 종류는 빼고)
    for (String categoryId : KoreanProductNames.findMentionedCategories(animalText)) {
      for (PetFoodSafety.Group group : PetFoodSafety.groupsOfCategory(categoryId)) {
        if (covered.add(group)) {
          targets.add(PetFoodSafety.Target.ofGroup(group));
        }
      }
    }
    return PetFoodSafety.answer(question, targets);
  }

  /** 질문에 나온 주제만. 아무 주제도 없으면 네 가지 모두. */
  static List<Topic> topicsOf(String question) {
    String normalized = question.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    List<Topic> topics = new ArrayList<>();
    for (Map.Entry<Topic, List<String>> entry : TOPIC_KEYWORDS.entrySet()) {
      for (String keyword : entry.getValue()) {
        if (normalized.contains(keyword)) {
          topics.add(entry.getKey());
          break;
        }
      }
    }
    // "왜 키우기 좋아?" → 근거가 되는 특징과 키우는 법
    if (asksWhy(normalized)) {
      for (Topic topic : List.of(Topic.TRAITS, Topic.CARE)) {
        if (!topics.contains(topic)) {
          topics.add(topic);
        }
      }
    }
    return topics.isEmpty() ? List.of(Topic.values()) : topics;
  }

  static boolean asksWhy(String question) {
    String normalized = question.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    for (String word : ChatIntentClassifier.REASON_WORDS) {
      if (normalized.contains(word)) {
        return true;
      }
    }
    return false;
  }

  private static String textOf(PetCareGuide.Entry entry, Topic topic) {
    switch (topic) {
      case CARE:
        return entry.care;
      case FOOD:
        return entry.food;
      case TRAITS:
        return entry.traits;
      default:
        return entry.health;
    }
  }

}

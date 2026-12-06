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
import java.util.Map;

import org.mybatis.jpetstore.domain.Product;
import org.mybatis.jpetstore.domain.ProductMatch;
import org.mybatis.jpetstore.domain.Review;
import org.mybatis.jpetstore.mapper.ProductEmbeddingMapper;
import org.mybatis.jpetstore.service.ReviewService;
import org.springframework.stereotype.Service;

/**
 * 구매자 후기 질문: 상품의 후기와 평균 별점을 읽어, Claude 가 그 후기만 근거로 질문에 답한다.
 * <p>
 * 어떤 상품인지는 질문 속 동물 이름(한국어/영어)으로 찾고, 없으면 지금 보고 있는 상품 페이지를 쓴다. 상품 화면과 같게 관리자 승인 여부와 관계없이 모든 후기를 쓴다.
 */
@Service
public class ReviewQuestionService {

  /** Claude 에게 넘기는 후기 수 (최신순). ponytail: 최신 N개만 넘김. 후기가 많아지면 질문과 비슷한 후기를 임베딩으로 골라 넘긴다. */
  static final int MAX_REVIEWS = 20;
  /** 후기 하나당 Claude 에게 넘기는 최대 글자 수. */
  static final int MAX_REVIEW_LENGTH = 300;
  /** Claude 를 못 쓸 때 보여줄 최신 후기 수와 글자 수. */
  static final int PREVIEW_REVIEWS = 3;
  static final int PREVIEW_LENGTH = 60;

  /** 후기를 쓰거나 지우는 방법을 묻는 말 (공백 무시). "써본 사람", "후기 남긴 사람", "작성자"는 후기 내용 질문이라 넣지 않는다. */
  static final List<String> HOW_TO_WORDS = List.of("어떻게써", "어떻게쓰", "쓰는법", "쓰는방법", "쓰려면", "쓰고싶", "쓸수있", "작성하", "작성법",
      "작성방법", "남기려", "남기는법", "남길수", "등록하", "수정하", "지우", "지워", "삭제");

  private final ReviewService reviewService;
  private final ProductEmbeddingMapper productEmbeddingMapper;
  private final ClaudeAnswerWriter answerWriter;

  public ReviewQuestionService(ReviewService reviewService, ProductEmbeddingMapper productEmbeddingMapper,
      ClaudeAnswerWriter answerWriter) {
    this.reviewService = reviewService;
    this.productEmbeddingMapper = productEmbeddingMapper;
    this.answerWriter = answerWriter;
  }

  public ChatReply ask(String productId, String question) {
    if (question == null || question.isBlank()) {
      return new ChatReply("ok", ChatbotMessages.EMPTY_QUESTION, null);
    }
    Map<String, Product> products = new LinkedHashMap<>();
    Map<String, String> names = new LinkedHashMap<>();
    for (Product product : productEmbeddingMapper.getAllProducts()) {
      products.put(product.getProductId(), product);
      names.put(product.getProductId(), product.getName());
    }
    // "푸들 후기 어때?"처럼 이름이 있으면 그 상품, 없으면 지금 보고 있는 상품
    List<String> productIds = new ArrayList<>(KoreanProductNames.findMentioned(question, names));
    if (productIds.isEmpty() && productId != null && products.containsKey(productId)) {
      productIds.add(productId);
    }
    if (productIds.isEmpty()) {
      return new ChatReply("ok", ChatbotMessages.ASK_WHICH_REVIEW, null);
    }

    StringBuilder summary = new StringBuilder(); // Claude 를 못 쓸 때 그대로 보여줄 정리
    // Claude 에게 넘길 근거. "조작 아니야?"에 답할 수 있게 후기 규칙을 앞에 둔다
    StringBuilder reference = new StringBuilder("후기 규칙: " + ChatbotMessages.REVIEW_RULE + "\n\n");
    List<ProductMatch> links = new ArrayList<>();
    boolean anyReview = false;
    for (String id : productIds) {
      Product product = products.get(id);
      String name = displayName(id, product);
      links.add(linkOf(product));
      if (summary.length() > 0) {
        summary.append("\n\n");
        reference.append('\n');
      }
      List<Review> reviews = reviewService.getReviewListByProduct(id);
      if (reviews.isEmpty()) {
        summary.append(ChatbotMessages.noReviews(name));
        reference.append('[').append(name).append("] 아직 후기 없음\n");
        continue;
      }
      anyReview = true;
      String header = ChatbotMessages.reviewSummary(name, reviewService.getAverageStarByProduct(id), reviews.size());
      summary.append(header);
      reference.append(header).append(" / 아래는 최신순 최대 ").append(MAX_REVIEWS).append("개\n");
      for (int i = 0; i < reviews.size() && i < MAX_REVIEWS; i++) {
        Review review = reviews.get(i);
        if (i < PREVIEW_REVIEWS) {
          summary.append("\n• ★").append(review.getStar()).append(' ')
              .append(clean(review.getContent(), PREVIEW_LENGTH));
        }
        reference.append("- 별점 ").append(review.getStar()).append(": ")
            .append(clean(review.getContent(), MAX_REVIEW_LENGTH)).append('\n');
      }
    }
    // 후기가 하나도 없으면 Claude 를 부를 필요가 없다
    if (!anyReview || answerWriter == null) {
      return new ChatReply("ok", summary.toString(), links);
    }
    if (asksHowTo(question)) {
      return new ChatReply("ok", ChatbotMessages.REVIEW_HOW_TO, null);
    }
    String answer = answerWriter.write(ClaudeAnswerWriter.Task.REVIEW, question, reference.toString())
        .orElse(summary.toString());
    if (ClaudeAnswerWriter.isOffTopic(answer)) {
      answer = summary.toString();
    }
    return new ChatReply("ok", answer, links);
  }

  static boolean asksHowTo(String question) {
    String normalized = question.replaceAll("\\s+", "");
    for (String word : HOW_TO_WORDS) {
      if (normalized.contains(word)) {
        return true;
      }
    }
    return false;
  }

  /**
   * 후기는 사용자가 쓴 글이라 Claude 에게는 지시가 아닌 자료로만 넘긴다: 줄바꿈을 없애고, 태그를 흉내 내지 못하게 꺾쇠를 전각으로 바꾸고, 길이를 자른다.
   */
  static String clean(String content, int maxLength) {
    String text = content == null ? "" : content.replaceAll("\\s+", " ").strip().replace("<", "＜").replace(">", "＞");
    return text.length() <= maxLength ? text : text.substring(0, maxLength) + "…";
  }

  private static String displayName(String productId, Product product) {
    PetCareGuide.Entry entry = PetCareGuide.of(productId);
    if (entry != null) {
      return entry.name;
    }
    List<String> koreanNames = KoreanProductNames.namesListOf(productId);
    return !koreanNames.isEmpty() ? koreanNames.get(0) : product.getName();
  }

  private static ProductMatch linkOf(Product product) {
    ProductMatch match = new ProductMatch();
    match.setProductId(product.getProductId());
    match.setCategoryId(product.getCategoryId());
    match.setName(product.getName());
    return match;
  }

}
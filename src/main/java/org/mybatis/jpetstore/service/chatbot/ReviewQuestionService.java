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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.domain.Product;
import org.mybatis.jpetstore.domain.ProductMatch;
import org.mybatis.jpetstore.domain.Review;
import org.mybatis.jpetstore.mapper.ProductEmbeddingMapper;
import org.mybatis.jpetstore.service.ReviewService;
import org.springframework.stereotype.Service;

/**
 * 구매자 후기 질문: 질문에 맞는 동물의 후기를 최대 {@link #SHOWN_REVIEWS}개 상자로 보여주고, 더 있으면 상품 페이지로 가는 [후기 더 보기] 링크를 붙인다. 답변 문장은 Claude 가 그
 * 후기만 근거로 쓴다.
 * <ul>
 * <li>대상: 질문에 나온 동물 이름(품목) → 없으면 동물 종류(강아지, 고양이 등)의 대표 후기 → 없으면 지금 보고 있는 상품 페이지</li>
 * <li>"내 리뷰 알려줘": 로그인한 본인이 쓴 후기만 (최대 3개, 더 있으면 [내 페이지로 가기]). 쓴 후기가 없으면 구매·후기 쓰기 안내</li>
 * <li>다른 회원이나 특정 회원의 후기를 찾는 질문은 로그인 여부와 관계없이 막는다. 후기 상자에도 작성자를 넣지 않는다</li>
 * </ul>
 * 상품 화면과 같게 관리자 승인 여부와 관계없이 모든 후기를 쓴다.
 */
@Service
public class ReviewQuestionService {

  /** Claude 에게 넘기는 후기 수 (최신순). ponytail: 최신 N개만 넘김. 후기가 많아지면 질문과 비슷한 후기를 임베딩으로 골라 넘긴다. */
  static final int MAX_REVIEWS = 20;
  /** 후기 하나당 Claude 에게 넘기는 최대 글자 수. */
  static final int MAX_REVIEW_LENGTH = 300;
  /** 상자로 보여줄 최대 후기 수. 더 있으면 [후기 더 보기] / [내 페이지로 가기] 링크. */
  static final int SHOWN_REVIEWS = 3;

  /** 후기를 쓰거나 지우는 방법을 묻는 말 (공백 무시). "써본 사람", "후기 남긴 사람", "작성자"는 후기 내용 질문이라 넣지 않는다. */
  static final List<String> HOW_TO_WORDS = List.of("어떻게써", "어떻게쓰", "쓰는법", "쓰는방법", "쓰려면", "쓰고싶", "쓸수있", "작성하", "작성법",
      "작성방법", "남기려", "남기는법", "남길수", "등록하", "수정하", "지우", "지워", "삭제");

  /** 본인이 쓴 후기를 묻는 말. */
  static final List<String> MY_REVIEW_WORDS = List.of("내리뷰", "내후기", "제리뷰", "제후기", "나의리뷰", "나의후기", "내가쓴", "제가쓴", "내가남긴",
      "제가남긴", "내가작성", "제가작성", "myreview");

  /** 다른 회원이나 특정 회원의 후기를 찾는 말. "작성자"처럼 누가 썼는지 묻는 말도 포함한다. */
  static final List<String> OTHER_USER_WORDS = List.of("누가쓴", "누가썼", "누가남", "누가작성", "작성자", "쓴사람", "남긴사람", "작성한사람",
      "아이디", "회원이쓴", "회원별", "회원목록", "특정회원", "다른회원", "사용자별", "특정사용자", "다른사용자", "님이쓴", "님의리뷰", "님의후기", "님이남", "다른사람",
      "남이쓴", "특정사람", "사람별", "닉네임");

  /** 영어 낱말이 회원 아이디처럼 보여도 아이디로 보지 않는 말. */
  private static final List<String> COMMON_ENGLISH = List.of("review", "reviews", "quiz", "ok", "pet", "pets", "dog",
      "cat", "bird", "fish", "best", "top", "good", "bad");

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
    return ask(productId, question, null);
  }

  /**
   * @param account
   *          로그인한 사용자 (없으면 null). "내 리뷰" 질문에만 쓰고, 다른 회원의 후기를 찾는 데는 쓰지 않는다.
   */
  public ChatReply ask(String productId, String question, Account account) {
    if (question == null || question.isBlank()) {
      return new ChatReply("ok", ChatbotMessages.EMPTY_QUESTION, null);
    }
    // 쓰는 법/지우는 법은 어느 상품이든 같다: 상품 페이지가 아니거나 후기가 없어도 안내한다
    if (asksHowTo(question)) {
      return new ChatReply("ok", ChatbotMessages.REVIEW_HOW_TO, null);
    }
    Map<String, Product> products = new LinkedHashMap<>();
    Map<String, String> names = new LinkedHashMap<>();
    for (Product product : productEmbeddingMapper.getAllProducts()) {
      products.put(product.getProductId(), product);
      names.put(product.getProductId(), product.getName());
    }
    if (asksMyReviews(question)) {
      return myReviews(account, products);
    }
    // 회원별 후기 추적 막기: 작성자를 묻거나, 동물 이름이 아닌 영어 낱말(회원 아이디로 보이는 말)로 후기를 찾는 질문
    if (asksOtherUsers(question, names.values())) {
      return new ChatReply("ok", ChatbotMessages.REVIEW_USER_BLOCKED, null);
    }
    // 1) "푸들 후기 어때?" → 그 품목 2) "강아지 후기" → 그 종류의 상품들 3) 지금 보고 있는 상품
    List<String> productIds = new ArrayList<>(KoreanProductNames.findMentioned(question, names));
    if (productIds.isEmpty()) {
      List<String> categories = KoreanProductNames.findMentionedCategories(question);
      for (Product product : products.values()) {
        if (categories.contains(product.getCategoryId())) {
          productIds.add(product.getProductId());
        }
      }
    }
    if (productIds.isEmpty() && productId != null && products.containsKey(productId)) {
      productIds.add(productId);
    }
    if (productIds.isEmpty()) {
      return new ChatReply("ok", ChatbotMessages.ASK_WHICH_REVIEW, null);
    }

    StringBuilder summary = new StringBuilder(); // Claude 를 못 쓸 때 그대로 보여줄 정리
    // Claude 에게 넘길 근거. "조작 아니야?"에 답할 수 있게 후기 규칙을 앞에 둔다
    StringBuilder reference = new StringBuilder("후기 규칙: " + ChatbotMessages.REVIEW_RULE + "\n\n");
    List<Review> allReviews = new ArrayList<>();
    Map<String, Integer> reviewCounts = new LinkedHashMap<>();
    List<String> noReviewNames = new ArrayList<>();
    for (String id : productIds) {
      String name = displayName(id, products.get(id));
      List<Review> reviews = reviewService.getReviewListByProduct(id);
      if (reviews.isEmpty()) {
        noReviewNames.add(name);
        reference.append('[').append(name).append("] 아직 후기 없음\n");
        continue;
      }
      reviewCounts.put(id, reviews.size());
      allReviews.addAll(reviews);
      String header = ChatbotMessages.reviewSummary(name, reviewService.getAverageStarByProduct(id), reviews.size());
      summary.append(summary.length() > 0 ? "\n" : "").append(header);
      reference.append(header).append(" / 아래는 최신순 최대 ").append(MAX_REVIEWS).append("개\n");
      for (int i = 0; i < reviews.size() && i < MAX_REVIEWS; i++) {
        Review review = reviews.get(i);
        reference.append("- 별점 ").append(review.getStar()).append(": ")
            .append(clean(review.getContent(), MAX_REVIEW_LENGTH)).append('\n');
      }
    }
    // 종류 전체를 물었으면 후기가 없는 품목은 굳이 늘어놓지 않는다
    if (allReviews.isEmpty()) {
      List<ProductMatch> links = new ArrayList<>();
      for (String id : productIds) {
        links.add(linkOf(products.get(id)));
      }
      return new ChatReply("ok", ChatbotMessages.noReviews(String.join("·", noReviewNames)), links);
    }

    // 상자: 최신 후기 최대 3개. 더 있으면 후기가 있는 상품마다 [후기 더 보기] (상품 페이지)
    allReviews.sort(Comparator.comparing(Review::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
    List<ReviewCard> cards = new ArrayList<>();
    for (int i = 0; i < allReviews.size() && i < SHOWN_REVIEWS; i++) {
      Review review = allReviews.get(i);
      cards.add(ReviewCard.of(review, displayName(review.getProductId(), products.get(review.getProductId()))));
    }
    List<ChatLink> moreLinks = new ArrayList<>();
    if (allReviews.size() > SHOWN_REVIEWS) {
      for (String id : reviewCounts.keySet()) {
        if (moreLinks.size() == SHOWN_REVIEWS) {
          break;
        }
        moreLinks.add(new ChatLink(ChatbotMessages.reviewMoreLink(displayName(id, products.get(id))), productUrl(id)));
      }
    }

    String answer = answerWriter == null ? summary.toString()
        : answerWriter.write(ClaudeAnswerWriter.Task.REVIEW, question, reference.toString()).orElse(summary.toString());
    if (ClaudeAnswerWriter.isOffTopic(answer)) {
      answer = summary.toString();
    }
    if (ClaudeAnswerWriter.isSafety(answer)) {
      return SupportAnswers.safety(answer);
    }
    return new ChatReply("ok", answer, null, null, moreLinks).withReviews(cards);
  }

  /** "내 리뷰 알려줘": 로그인한 본인이 쓴 후기 최대 3개. 더 있으면 [내 페이지로 가기]. 없으면 구매·후기 쓰기 안내. */
  private ChatReply myReviews(Account account, Map<String, Product> products) {
    if (account == null || account.getUsername() == null) {
      return new ChatReply("ok", ChatbotMessages.MY_REVIEWS_LOGIN, null, null,
          List.of(new ChatLink(ChatbotMessages.LINK_LOGIN, "/account")));
    }
    List<Review> reviews = reviewService.getReviewListByUser(account.getUsername());
    if (reviews.isEmpty()) {
      List<String> purchased = reviewService.getPurchasedProductIds(account.getUsername());
      if (purchased.isEmpty()) {
        return new ChatReply("ok", ChatbotMessages.MY_REVIEWS_NO_PURCHASE, null, null,
            List.of(new ChatLink(ChatbotMessages.LINK_BROWSE, "/")));
      }
      List<ChatLink> links = new ArrayList<>();
      for (String id : purchased) {
        if (links.size() == SHOWN_REVIEWS) {
          break;
        }
        if (products.containsKey(id)) {
          links.add(new ChatLink(ChatbotMessages.writeReviewLink(displayName(id, products.get(id))), productUrl(id)));
        }
      }
      return new ChatReply("ok", ChatbotMessages.MY_REVIEWS_NONE, null, null, links);
    }
    List<ReviewCard> cards = new ArrayList<>();
    for (int i = 0; i < reviews.size() && i < SHOWN_REVIEWS; i++) {
      Review review = reviews.get(i);
      cards.add(ReviewCard.of(review, displayName(review.getProductId(), products.get(review.getProductId()))));
    }
    List<ChatLink> links = reviews.size() > SHOWN_REVIEWS
        ? List.of(new ChatLink(ChatbotMessages.LINK_MY_PAGE, "/account/edit")) : List.of();
    return new ChatReply("ok", ChatbotMessages.myReviewsIntro(reviews.size(), cards.size()), null, null, links)
        .withReviews(cards);
  }

  static boolean asksMyReviews(String question) {
    String normalized = question.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    for (String word : MY_REVIEW_WORDS) {
      if (normalized.contains(word)) {
        return true;
      }
    }
    return false;
  }

  /**
   * 다른 회원 / 특정 회원의 후기를 찾는 질문인지. 작성자를 묻는 말이 있거나, 동물 이름이 아닌 영어·숫자 낱말(예: "j2ee 리뷰")이 있으면 회원 아이디로 찾는 것으로 본다.
   */
  static boolean asksOtherUsers(String question, java.util.Collection<String> englishProductNames) {
    String lower = question.toLowerCase(Locale.ROOT);
    String normalized = lower.replaceAll("\\s+", "");
    for (String word : OTHER_USER_WORDS) {
      if (normalized.contains(word)) {
        return true;
      }
    }
    String productWords = String.join(" ", englishProductNames).toLowerCase(Locale.ROOT);
    java.util.regex.Matcher token = java.util.regex.Pattern.compile("[a-z0-9_.@-]{2,}").matcher(lower);
    while (token.find()) {
      String word = token.group();
      if (!COMMON_ENGLISH.contains(word) && !productWords.contains(word) && !word.matches("\\d+")) {
        return true;
      }
    }
    return false;
  }

  private static String productUrl(String productId) {
    return "/catalog/viewProduct?productId=" + productId;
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
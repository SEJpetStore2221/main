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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.mybatis.jpetstore.domain.Item;
import org.mybatis.jpetstore.domain.Product;
import org.mybatis.jpetstore.domain.ProductMatch;
import org.mybatis.jpetstore.mapper.ItemMapper;
import org.mybatis.jpetstore.mapper.ProductEmbeddingMapper;
import org.springframework.stereotype.Service;

/**
 * 상품 상담 챗봇: 질문을 임베딩해 pgvector 에서 가까운 상품을 찾아 추천한다 (RAG 의 검색 단계).
 * <p>
 * TODO 답변 문장 생성 LLM 을 붙이면 {@link #answer} 에서 검색된 상품을 프롬프트 컨텍스트로 넘기면 된다.
 */
@Service
public class ChatbotService {

  /** 추천 상품 최대 개수. */
  static final int TOP_K = 3;

  /** 이보다 유사도가 낮으면 관련 없는 상품으로 본다. 실제 질문으로 확인하며 조정. */
  static final double MIN_SIMILARITY = 0.3;

  private final EmbeddingClient embeddingClient;
  private final ProductEmbeddingMapper productEmbeddingMapper;
  private final ItemMapper itemMapper;

  public ChatbotService(EmbeddingClient embeddingClient, ProductEmbeddingMapper productEmbeddingMapper,
      ItemMapper itemMapper) {
    this.embeddingClient = embeddingClient;
    this.productEmbeddingMapper = productEmbeddingMapper;
    this.itemMapper = itemMapper;
  }

  public ChatReply answer(String question) {
    if (question == null || question.isBlank()) {
      return new ChatReply("ok", "궁금한 점을 입력해 주세요. 예) 아이와 키우기 좋은 순한 반려동물 추천해줘", null);
    }
    List<ProductMatch> matches = findRelatedProducts(question);
    if (matches.isEmpty()) {
      return new ChatReply("ok", "질문과 관련된 상품을 찾지 못했어요. 동물 종류나 원하는 특징을 넣어 다시 질문해 주세요.", matches);
    }
    return new ChatReply("ok", "질문과 관련 있는 상품을 찾았어요.", matches);
  }

  /**
   * 가격/남은 수량 질문: 관련 상품의 품목별 이름, 가격, 남은 수량을 알려주고 장바구니에 담을지 묻는다.
   *
   * @param currentProductId
   *          사용자가 보고 있는 상품 페이지 (없으면 null). "이거 얼마야?"처럼 가리키는 말이면 이 상품을 쓴다.
   */
  public ChatReply answerPriceAndStock(String question, String currentProductId) {
    boolean hasCurrent = currentProductId != null && !currentProductId.isBlank();
    boolean blank = question == null || question.isBlank();
    List<String> productIds = new ArrayList<>();
    if (hasCurrent && (blank || refersToCurrentProduct(question))) {
      productIds.add(currentProductId);
    } else if (!blank) {
      // 상품 이름(한국어/영어)이 들어 있으면 API 호출 없이 그 상품을 쓴다
      Map<String, String> names = new LinkedHashMap<>();
      for (Product product : productEmbeddingMapper.getAllProducts()) {
        names.put(product.getProductId(), product.getName());
      }
      productIds.addAll(KoreanProductNames.findMentioned(question, names));
      if (productIds.isEmpty()) {
        for (ProductMatch match : findRelatedProducts(question)) {
          productIds.add(match.getProductId());
        }
      }
      if (productIds.isEmpty() && hasCurrent) {
        productIds.add(currentProductId);
      }
    }

    List<ItemOffer> offers = new ArrayList<>();
    for (String productId : productIds) {
      for (Item item : itemMapper.getItemListByProduct(productId)) {
        offers.add(ItemOffer.of(item, itemMapper.getInventoryQuantity(item.getItemId())));
      }
    }
    if (offers.isEmpty()) {
      return new ChatReply("ok", "어떤 상품의 가격이나 남은 수량이 궁금한지 알려주세요. 예) 푸들 가격 얼마야?", null);
    }
    boolean anyInStock = false;
    for (ItemOffer offer : offers) {
      anyInStock |= offer.isInStock();
    }
    String reply = "관련 상품의 가격과 남은 수량이에요.";
    reply += anyInStock ? "\n이 상품을 장바구니에 담을까요? 원하는 품목의 [장바구니 담기] 버튼을 눌러 주세요." : "\n아쉽게도 지금은 모두 품절이에요.";
    return new ChatReply("ok", reply, null, offers);
  }

  /** "이거", "이 상품"처럼 지금 보고 있는 상품을 가리키는지 (공백 무시). */
  static boolean refersToCurrentProduct(String question) {
    if (question == null) {
      return false;
    }
    String normalized = question.replaceAll("\\s+", "");
    for (String word : CURRENT_PRODUCT_WORDS) {
      if (normalized.contains(word)) {
        return true;
      }
    }
    return false;
  }

  private static final List<String> CURRENT_PRODUCT_WORDS = List.of("이거", "이것", "이건", "이상품", "이제품", "이아이", "얘", "이동물",
      "이녀석", "여기");

  /** 질문을 임베딩해 유사도가 기준 이상인 상품을 최대 {@link #TOP_K}개 찾는다. */
  private List<ProductMatch> findRelatedProducts(String question) {
    ensureProductsIndexed();
    float[] queryVector = embeddingClient.embed(List.of(question.trim()), EmbeddingClient.InputType.QUERY).get(0);
    List<ProductMatch> matches = new ArrayList<>();
    for (ProductMatch match : productEmbeddingMapper.findNearestProducts(toVectorLiteral(queryVector), TOP_K)) {
      if (match.getSimilarity() >= MIN_SIMILARITY) {
        matches.add(match);
      }
    }
    return matches;
  }

  /** 임베딩이 없거나 원문(상품 정보/한국어 이름)이 바뀐 상품만 다시 색인한다. 상품은 16개뿐이라 API 한 번으로 끝난다. */
  synchronized void ensureProductsIndexed() {
    List<Product> products = productEmbeddingMapper.getAllProducts();
    Map<String, String> stored = new HashMap<>();
    for (Map<String, String> row : productEmbeddingMapper.getEmbeddedContents()) {
      stored.put(row.get("productId"), row.get("content"));
    }
    List<Product> changed = new ArrayList<>();
    List<String> contents = new ArrayList<>();
    for (Product product : products) {
      String content = toDocument(product);
      if (!content.equals(stored.get(product.getProductId()))) {
        changed.add(product);
        contents.add(content);
      }
    }
    if (changed.isEmpty()) {
      return;
    }
    List<float[]> vectors = embeddingClient.embed(contents, EmbeddingClient.InputType.DOCUMENT);
    for (int i = 0; i < changed.size(); i++) {
      productEmbeddingMapper.upsertEmbedding(changed.get(i).getProductId(), contents.get(i),
          embeddingClient.modelName(), toVectorLiteral(vectors.get(i)));
    }
  }

  /** 상품 설명에는 &lt;image&gt; 태그가 섞여 있으므로 제거한 뒤 임베딩한다. */
  static String toDocument(Product product) {
    String description = product.getDescription() == null ? ""
        : product.getDescription().replaceAll("<[^>]*>", "").trim();
    String koreanNames = KoreanProductNames.namesOf(product.getProductId());
    return "Category: " + product.getCategoryId() + ". Name: " + product.getName()
        + (koreanNames.isEmpty() ? "" : ". Korean name: " + koreanNames) + ". Description: " + description;
  }

  /** pgvector 입력 형식 "[0.1,0.2,...]". */
  static String toVectorLiteral(float[] vector) {
    StringBuilder sb = new StringBuilder(vector.length * 10).append('[');
    for (int i = 0; i < vector.length; i++) {
      if (i > 0) {
        sb.append(',');
      }
      sb.append(vector[i]);
    }
    return sb.append(']').toString();
  }

}

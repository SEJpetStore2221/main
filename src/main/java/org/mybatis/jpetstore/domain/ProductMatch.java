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
package org.mybatis.jpetstore.domain;

import java.io.Serializable;

/**
 * 챗봇 벡터 검색 결과 한 건 (상품 + 질문과의 코사인 유사도).
 */
public class ProductMatch implements Serializable {

  private static final long serialVersionUID = 1L;

  private String productId;
  private String categoryId;
  private String name;
  private double similarity;

  /**
   * 상품 카드로 보여줄 상품 (유사도 0). 검색 없이 고른 상품을 답변에 붙일 때 쓴다.
   *
   * @param product
   *          상품
   *
   * @return 상품 번호, 카테고리, 이름을 채운 결과
   */
  public static ProductMatch of(Product product) {
    ProductMatch match = new ProductMatch();
    match.setProductId(product.getProductId());
    match.setCategoryId(product.getCategoryId());
    match.setName(product.getName());
    return match;
  }

  public String getProductId() {
    return productId;
  }

  public void setProductId(String productId) {
    this.productId = productId;
  }

  public String getCategoryId() {
    return categoryId;
  }

  public void setCategoryId(String categoryId) {
    this.categoryId = categoryId;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public double getSimilarity() {
    return similarity;
  }

  public void setSimilarity(double similarity) {
    this.similarity = similarity;
  }

}

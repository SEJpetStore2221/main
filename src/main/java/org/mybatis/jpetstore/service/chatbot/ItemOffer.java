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

import java.math.BigDecimal;

import org.mybatis.jpetstore.domain.Item;

/**
 * 챗봇이 보여주는 판매 품목 한 건 (상품명, 품목 설명, 가격, 남은 수량). 챗봇의 [장바구니 담기] 버튼이 itemId 를 쓴다.
 */
public class ItemOffer {

  private final String itemId;
  private final String productId;
  private final String productName;
  private final String description;
  private final BigDecimal listPrice;
  private final int quantity;

  public ItemOffer(String itemId, String productId, String productName, String description, BigDecimal listPrice,
      int quantity) {
    this.itemId = itemId;
    this.productId = productId;
    this.productName = productName;
    this.description = description;
    this.listPrice = listPrice;
    this.quantity = quantity;
  }

  /** 품목 설명은 attribute1~5 중 값이 있는 것을 이어 붙인다 (예: "Adult Male"). */
  static ItemOffer of(Item item, int quantity) {
    StringBuilder description = new StringBuilder();
    for (String attribute : new String[] { item.getAttribute1(), item.getAttribute2(), item.getAttribute3(),
        item.getAttribute4(), item.getAttribute5() }) {
      if (attribute != null && !attribute.isBlank()) {
        if (description.length() > 0) {
          description.append(' ');
        }
        description.append(attribute.trim());
      }
    }
    String productId = item.getProduct() == null ? null : item.getProduct().getProductId();
    String productName = item.getProduct() == null ? null : item.getProduct().getName();
    return new ItemOffer(item.getItemId(), productId, productName, description.toString(), item.getListPrice(),
        quantity);
  }

  public String getItemId() {
    return itemId;
  }

  public String getProductId() {
    return productId;
  }

  public String getProductName() {
    return productName;
  }

  public String getDescription() {
    return description;
  }

  public BigDecimal getListPrice() {
    return listPrice;
  }

  public int getQuantity() {
    return quantity;
  }

  public boolean isInStock() {
    return quantity > 0;
  }

}

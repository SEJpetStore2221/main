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
import java.util.Date;

/**
 * An animal (product) a user bought in one order, with a summary of the pre-purchase quiz taken for it.
 */
public class PurchasedAnimal implements Serializable {

  private static final long serialVersionUID = 8170528405930224517L;

  private int orderId;
  private Date orderDate;
  private String productId;
  private String productName;
  private int quantity;
  private int quizCount;
  private int firstTryCount;

  public boolean isQuizTaken() {
    return quizCount > 0;
  }

  public int getOrderId() {
    return orderId;
  }

  public void setOrderId(int orderId) {
    this.orderId = orderId;
  }

  public Date getOrderDate() {
    return orderDate;
  }

  public void setOrderDate(Date orderDate) {
    this.orderDate = orderDate;
  }

  public String getProductId() {
    return productId;
  }

  public void setProductId(String productId) {
    this.productId = productId;
  }

  public String getProductName() {
    return productName;
  }

  public void setProductName(String productName) {
    this.productName = productName;
  }

  public int getQuantity() {
    return quantity;
  }

  public void setQuantity(int quantity) {
    this.quantity = quantity;
  }

  public int getQuizCount() {
    return quizCount;
  }

  public void setQuizCount(int quizCount) {
    this.quizCount = quizCount;
  }

  public int getFirstTryCount() {
    return firstTryCount;
  }

  public void setFirstTryCount(int firstTryCount) {
    this.firstTryCount = firstTryCount;
  }

}

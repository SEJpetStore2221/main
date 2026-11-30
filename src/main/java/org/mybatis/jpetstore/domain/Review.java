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
import java.time.LocalDateTime;

public class Review implements Serializable {

  private static final long serialVersionUID = 1L;

  private int reviewId;
  private String productId;
  private String userId;
  private int star;
  private String content;
  private LocalDateTime createdAt;

  public void setReviewId(int reviewId) {
    this.reviewId = reviewId;
  }

  public void setProductId(String productId) {
    this.productId = productId;
  }

  public void setStar(int star) {
    this.star = star;
  }

  public void setUserId(String userId) {
    this.userId = userId;
  }

  public void setContent(String content) {
    this.content = content;
  }

  public void setCreatedAt(LocalDateTime createDate) {
    this.createdAt = createDate;
  }

  public int getReviewId() {
    return reviewId;
  }

  public String getProductId() {
    return productId;
  }

  public String getUserId() {
    return userId;
  }

  public int getStar() {
    return star;
  }

  public String getContent() {
    return content;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }
}

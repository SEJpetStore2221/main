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

public class ModeratedReview {
  private long version;

  public long getVersion() {
    return version;
  }

  public void setVersion(long value) {
    version = value;
  }

  private int reviewId;
  private String productId;
  private String productName;
  private String userId;
  private int star;
  private String content;
  private String status;
  private String reviewedBy;
  private String rejectionReason;
  private java.time.LocalDateTime createdAt;
  private java.time.LocalDateTime reviewedAt;

  public int getReviewId() {
    return reviewId;
  }

  public void setReviewId(int value) {
    reviewId = value;
  }

  public String getProductId() {
    return productId;
  }

  public void setProductId(String value) {
    productId = value;
  }

  public String getProductName() {
    return productName;
  }

  public void setProductName(String value) {
    productName = value;
  }

  public String getUserId() {
    return userId;
  }

  public void setUserId(String value) {
    userId = value;
  }

  public int getStar() {
    return star;
  }

  public void setStar(int value) {
    star = value;
  }

  public String getContent() {
    return content;
  }

  public void setContent(String value) {
    content = value;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String value) {
    status = value;
  }

  public String getReviewedBy() {
    return reviewedBy;
  }

  public void setReviewedBy(String value) {
    reviewedBy = value;
  }

  public String getRejectionReason() {
    return rejectionReason;
  }

  public void setRejectionReason(String value) {
    rejectionReason = value;
  }

  public java.time.LocalDateTime getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(java.time.LocalDateTime value) {
    createdAt = value;
  }

  public java.time.LocalDateTime getReviewedAt() {
    return reviewedAt;
  }

  public void setReviewedAt(java.time.LocalDateTime value) {
    reviewedAt = value;
  }
}

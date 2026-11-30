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

public class ReviewQuizSource {
  private Integer reviewId;

  public Integer getReviewId() {
    return reviewId;
  }

  public void setReviewId(Integer value) {
    reviewId = value;
  }

  private int originalReviewId;

  public int getOriginalReviewId() {
    return originalReviewId;
  }

  public void setOriginalReviewId(int value) {
    originalReviewId = value;
  }

  private String sourceAuthor;

  public String getSourceAuthor() {
    return sourceAuthor;
  }

  public void setSourceAuthor(String value) {
    sourceAuthor = value;
  }

  private String sourceContent;

  public String getSourceContent() {
    return sourceContent;
  }

  public void setSourceContent(String value) {
    sourceContent = value;
  }

  private String sourceStatus;

  public String getSourceStatus() {
    return sourceStatus;
  }

  public void setSourceStatus(String value) {
    sourceStatus = value;
  }

  private java.time.LocalDateTime sourceCreatedAt;

  public java.time.LocalDateTime getSourceCreatedAt() {
    return sourceCreatedAt;
  }

  public void setSourceCreatedAt(java.time.LocalDateTime value) {
    sourceCreatedAt = value;
  }

  public boolean isChanged() {
    return !"APPROVED".equals(sourceStatus);
  }
}

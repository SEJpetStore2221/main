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

import java.time.LocalDateTime;

/**
 * A review an AI quiz candidate was generated from, with the review's current state.
 */
public class ReviewQuizSource {

  private Integer reviewId;
  private int originalReviewId;
  private String sourceAuthor;
  private String sourceContent;
  private String sourceStatus;
  private LocalDateTime sourceCreatedAt;

  public Integer getReviewId() {
    return reviewId;
  }

  public void setReviewId(Integer value) {
    reviewId = value;
  }

  public int getOriginalReviewId() {
    return originalReviewId;
  }

  public void setOriginalReviewId(int value) {
    originalReviewId = value;
  }

  public String getSourceAuthor() {
    return sourceAuthor;
  }

  public void setSourceAuthor(String value) {
    sourceAuthor = value;
  }

  public String getSourceContent() {
    return sourceContent;
  }

  public void setSourceContent(String value) {
    sourceContent = value;
  }

  public String getSourceStatus() {
    return sourceStatus;
  }

  public void setSourceStatus(String value) {
    sourceStatus = value;
  }

  public LocalDateTime getSourceCreatedAt() {
    return sourceCreatedAt;
  }

  public void setSourceCreatedAt(LocalDateTime value) {
    sourceCreatedAt = value;
  }

  public boolean isChanged() {
    return !"APPROVED".equals(sourceStatus);
  }
}

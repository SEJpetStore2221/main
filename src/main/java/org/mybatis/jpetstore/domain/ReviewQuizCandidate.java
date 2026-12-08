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
import java.util.Arrays;
import java.util.List;

/**
 * A review-based AI quiz candidate, stored separately from published quizzes.
 */
public class ReviewQuizCandidate implements Serializable {

  private static final long serialVersionUID = 2794738572037915839L;

  private int candidateId;
  private boolean productChanged;
  private String currentProductDescription;
  private String productId;
  private String productName;
  private String question;
  private String choice1;
  private String choice2;
  private String choice3;
  private String choice4;
  private int answer;
  private String explanation;
  private String status;
  private String reviewedBy;
  private String rejectionReason;
  private LocalDateTime createdAt;
  private LocalDateTime reviewedAt;
  private long version;
  private String generationRequestId;
  private String generationPayloadHash;
  private Integer publishedQuizId;
  private boolean publicationCurrent;

  public boolean isProductChanged() {
    return productChanged;
  }

  public void setProductChanged(boolean value) {
    productChanged = value;
  }

  public String getCurrentProductDescription() {
    return currentProductDescription;
  }

  public void setCurrentProductDescription(String value) {
    currentProductDescription = value;
  }

  public int getCandidateId() {
    return candidateId;
  }

  public void setCandidateId(int candidateId) {
    this.candidateId = candidateId;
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

  public String getQuestion() {
    return question;
  }

  public void setQuestion(String question) {
    this.question = question;
  }

  public String getChoice1() {
    return choice1;
  }

  public void setChoice1(String choice1) {
    this.choice1 = choice1;
  }

  public String getChoice2() {
    return choice2;
  }

  public void setChoice2(String choice2) {
    this.choice2 = choice2;
  }

  public String getChoice3() {
    return choice3;
  }

  public void setChoice3(String choice3) {
    this.choice3 = choice3;
  }

  public String getChoice4() {
    return choice4;
  }

  public void setChoice4(String choice4) {
    this.choice4 = choice4;
  }

  public int getAnswer() {
    return answer;
  }

  public void setAnswer(int answer) {
    this.answer = answer;
  }

  public String getExplanation() {
    return explanation;
  }

  public void setExplanation(String explanation) {
    this.explanation = explanation;
  }

  /**
   * Returns the four choices in display order (choice 1 is index 0).
   *
   * @return the choices
   */
  public List<String> getChoices() {
    return Arrays.asList(choice1, choice2, choice3, choice4);
  }

  /**
   * Checks a selected choice.
   *
   * @param choice
   *          the selected choice number (1~4)
   *
   * @return true if the choice is the answer
   */
  public boolean isCorrect(int choice) {
    return choice == answer;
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

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(LocalDateTime value) {
    createdAt = value;
  }

  public LocalDateTime getReviewedAt() {
    return reviewedAt;
  }

  public void setReviewedAt(LocalDateTime value) {
    reviewedAt = value;
  }

  public long getVersion() {
    return version;
  }

  public void setVersion(long value) {
    version = value;
  }

  public String getGenerationRequestId() {
    return generationRequestId;
  }

  public void setGenerationRequestId(String value) {
    generationRequestId = value;
  }

  public String getGenerationPayloadHash() {
    return generationPayloadHash;
  }

  public void setGenerationPayloadHash(String value) {
    generationPayloadHash = value;
  }

  public Integer getPublishedQuizId() {
    return publishedQuizId;
  }

  public void setPublishedQuizId(Integer value) {
    publishedQuizId = value;
  }

  public boolean getPublicationCurrent() {
    return publicationCurrent;
  }

  public void setPublicationCurrent(boolean value) {
    publicationCurrent = value;
  }
}

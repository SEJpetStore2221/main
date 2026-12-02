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
package org.mybatis.jpetstore.service;

import java.util.List;
import java.util.Optional;

import org.mybatis.jpetstore.domain.Review;
import org.springframework.stereotype.Service;

/**
 * Asks Claude to write one pre-purchase quiz question from approved reviews of one product.
 */
@Service
public class ReviewQuizWriter {

  /**
   * @return the draft, or empty when Claude is not configured or the call failed
   */
  public Optional<QuizDraft> write(String productId, List<Review> reviews) {
    return Optional.empty();
  }

}
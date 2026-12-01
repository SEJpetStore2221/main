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

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mybatis.jpetstore.domain.ReviewQuizCandidate;
import org.mybatis.jpetstore.mapper.AdminQuizMapper;
import org.mybatis.jpetstore.mapper.MapperTestContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = ReviewQuizRegistrationConcurrencyTest.Config.class)
class ReviewQuizRegistrationConcurrencyTest {
  @Configuration
  @EnableTransactionManagement
  @Import(MapperTestContext.class)
  static class Config {
    @Bean
    ReviewQuizCandidateService intake(AdminQuizMapper mapper) {
      return new ReviewQuizCandidateService(mapper);
    }
  }

  @Autowired
  ReviewQuizCandidateService intake;
  @Autowired
  JdbcTemplate jdbc;

  private ReviewQuizCandidate candidate() {
    ReviewQuizCandidate q = new ReviewQuizCandidate();
    q.setProductId("FI-SW-01");
    q.setQuestion("동시 요청 확인");
    q.setChoice1("가");
    q.setChoice2("나");
    q.setChoice3("다");
    q.setChoice4("라");
    q.setAnswer(1);
    q.setExplanation("해설");
    return q;
  }

  @Test
  void concurrentRetriesCommitOneCandidateAndOneSource() throws Exception {
    jdbc.update("insert into adminuser(userid) values('j2ee')");
    jdbc.update("insert into review_moderation(reviewid,is_approved,reviewed_by) values(1,1,'j2ee')");
    CyclicBarrier barrier = new CyclicBarrier(2);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      java.util.concurrent.Callable<Integer> call = () -> {
        barrier.await(10, TimeUnit.SECONDS);
        return intake.submit("concurrent-generation", candidate(), Collections.singletonList(1));
      };
      Future<Integer> first = pool.submit(call);
      Future<Integer> second = pool.submit(call);
      assertThat(first.get(30, TimeUnit.SECONDS)).isEqualTo(second.get(30, TimeUnit.SECONDS));
      assertThat(jdbc.queryForObject("select count(*) from review_ai_quiz", Integer.class)).isEqualTo(1);
      assertThat(jdbc.queryForObject("select count(*) from review_ai_quiz_source", Integer.class)).isEqualTo(1);
    } finally {
      pool.shutdownNow();
    }
  }
}

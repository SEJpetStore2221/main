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
package org.mybatis.jpetstore.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mybatis.jpetstore.service.AdminReviewService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = MapperTestContext.class)
@Transactional
class AdminReviewMapperTest {
  @Autowired
  AdminReviewMapper mapper;
  @Autowired
  ReviewMapper reviews;
  @Autowired
  JdbcTemplate jdbc;

  @Test
  void moderationLifecycleAndDelete() {
    jdbc.update("insert into adminuser(userid) values ('j2ee')");
    AdminReviewService service = new AdminReviewService(mapper);
    int total = mapper.count("PENDING");
    assertThat(total).isPositive();
    assertThat(mapper.list("PENDING", 0)).allSatisfy(r -> assertThat(r.getStatus()).isEqualTo("PENDING"));
    service.moderate("j2ee", 1, 1, null);
    assertThat(mapper.count("APPROVED")).isEqualTo(1);
    assertThat(mapper.count("PENDING")).isEqualTo(total - 1);
    assertThat(mapper.list("APPROVED", 0).get(0).getReviewedAt()).isNotNull();
    assertThat(reviews.getReview(1)).isNotNull();
    service.moderate("j2ee", 1, 0, "근거 부족");
    assertThat(mapper.count("APPROVED")).isZero();
    assertThat(mapper.list("REJECTED", 0).get(0).getRejectionReason()).isEqualTo("근거 부족");
    service.moderate("j2ee", 1, 1, "이전 사유");
    assertThat(mapper.list("APPROVED", 0).get(0).getRejectionReason()).isNull();
    assertThat(jdbc.queryForObject("select count(*) from review_moderation where reviewid=1", Integer.class))
        .isEqualTo(1);
    reviews.deleteReview(1);
    assertThat(mapper.count("APPROVED")).isZero();
  }

  @Test
  void authorizationAndInvalidInput() {
    AdminReviewService service = new AdminReviewService(mapper);
    assertThatThrownBy(() -> service.list("ACID", "PENDING", 1)).isInstanceOf(ResponseStatusException.class);
    jdbc.update("insert into adminuser(userid) values ('j2ee')");
    assertThatThrownBy(() -> service.moderate("j2ee", 1, 0, " ")).isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> service.moderate("j2ee", 1, 2, null)).isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> service.moderate("j2ee", 999999, 1, null)).isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> service.list("j2ee", "INVALID", 1)).isInstanceOf(ResponseStatusException.class);
    assertThat(mapper.count("PENDING")).isPositive();
  }
}

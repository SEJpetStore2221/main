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
  AdminAccessMapper accessMapper;
  @Autowired
  JdbcTemplate jdbc;

  @Test
  void moderationLifecycleAndDelete() {
    jdbc.update("insert into adminuser(userid) values ('j2ee')");
    AdminReviewService service = new AdminReviewService(mapper,
        new org.mybatis.jpetstore.service.AdminAccessService(accessMapper));
    assertThat(mapper.list("PENDING", 0, "ID_DESC")).extracting(r -> r.getReviewId())
        .isSortedAccordingTo(java.util.Comparator.reverseOrder());
    assertThat(mapper.list("PENDING", 0, "ID_ASC")).extracting(r -> r.getReviewId()).isSorted();
    assertThat(mapper.list("PENDING", 0, "STAR_DESC")).extracting(r -> r.getStar())
        .isSortedAccordingTo(java.util.Comparator.reverseOrder());
    int total = mapper.count("PENDING");
    assertThat(total).isPositive();
    assertThat(mapper.list("PENDING", 0, "ID_DESC")).allSatisfy(r -> assertThat(r.getStatus()).isEqualTo("PENDING"));
    service.moderate("j2ee", 1, 1, null, mapper.getVersion(1) == null ? 0L : mapper.getVersion(1));
    assertThat(mapper.count("APPROVED")).isEqualTo(1);
    assertThat(mapper.count("PENDING")).isEqualTo(total - 1);
    assertThat(mapper.list("APPROVED", 0, "ID_DESC").get(0).getReviewedAt()).isNotNull();
    assertThat(reviews.getReview(1)).isNotNull();
    service.moderate("j2ee", 1, 0, "근거 부족", mapper.getVersion(1) == null ? 0L : mapper.getVersion(1));
    assertThat(mapper.count("APPROVED")).isZero();
    assertThat(mapper.list("REJECTED", 0, "ID_DESC").get(0).getRejectionReason()).isEqualTo("근거 부족");
    service.moderate("j2ee", 1, 1, "이전 사유", mapper.getVersion(1) == null ? 0L : mapper.getVersion(1));
    assertThat(mapper.list("APPROVED", 0, "ID_DESC").get(0).getRejectionReason()).isNull();
    assertThat(jdbc.queryForObject("select count(*) from review_moderation where reviewid=1", Integer.class))
        .isEqualTo(1);
    reviews.deleteReview(1);
    assertThat(mapper.count("APPROVED")).isZero();
  }

  @Test
  void authorizationAndInvalidInput() {
    AdminReviewService service = new AdminReviewService(mapper,
        new org.mybatis.jpetstore.service.AdminAccessService(accessMapper));
    assertThatThrownBy(() -> service.list("ACID", "PENDING", 1)).isInstanceOf(ResponseStatusException.class);
    jdbc.update("insert into adminuser(userid) values ('j2ee')");
    assertThatThrownBy(
        () -> service.moderate("j2ee", 1, 0, " ", mapper.getVersion(1) == null ? 0L : mapper.getVersion(1)))
            .isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(
        () -> service.moderate("j2ee", 1, 2, null, mapper.getVersion(1) == null ? 0L : mapper.getVersion(1)))
            .isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> service.moderate("j2ee", 999999, 1, null,
        mapper.getVersion(999999) == null ? 0L : mapper.getVersion(999999)))
            .isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> service.list("j2ee", "INVALID", 1)).isInstanceOf(ResponseStatusException.class);
    assertThat(mapper.count("PENDING")).isPositive();
  }

  @Test
  void searchAndSameResultPreservesTimestamp() {
    jdbc.update("insert into adminuser(userid) values ('j2ee')");
    AdminReviewService service = new AdminReviewService(mapper,
        new org.mybatis.jpetstore.service.AdminAccessService(accessMapper));
    assertThat(mapper.listFiltered("PENDING", 0, "ID_ASC", "Bulldog"))
        .allSatisfy(review -> assertThat(review.getProductName()).containsIgnoringCase("Bulldog"))
        .hasSize(mapper.countFiltered("PENDING", "Bulldog"));
    assertThat(mapper.countFiltered("PENDING", "j2ee")).isPositive();
    assertThat(mapper.countFiltered("PENDING", "' OR 1=1 --")).isZero();
    assertThat(mapper.countFiltered("PENDING", "%")).isZero();
    service.moderate("j2ee", 1, 1, null, mapper.getVersion(1) == null ? 0L : mapper.getVersion(1));
    jdbc.update("update review_moderation set reviewed_at=timestamp '2020-01-01 00:00:00' where reviewid=1");
    service.moderate("j2ee", 1, 1, null, mapper.getVersion(1) == null ? 0L : mapper.getVersion(1));
    assertThat(mapper.listFiltered("APPROVED", 0, "ID_ASC", "").get(0).getReviewedAt().getYear()).isEqualTo(2020);
    assertThatThrownBy(() -> service.list("j2ee", "PENDING", 1, "ID_ASC", "x".repeat(101)))
        .isInstanceOf(ResponseStatusException.class);
  }

  @Test
  void staleScreenCannotOverwriteAnotherDecision() {
    jdbc.update("insert into adminuser(userid) values ('j2ee')");
    AdminReviewService service = new AdminReviewService(mapper,
        new org.mybatis.jpetstore.service.AdminAccessService(accessMapper));
    assertThat(service.moderate("j2ee", 1, 1, null, 0L)).isTrue();
    long approvedVersion = mapper.getVersion(1);
    assertThatThrownBy(() -> service.moderate("j2ee", 1, 0, "오래된 화면", 0L)).isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("409");
    assertThat(mapper.getApproval(1)).isEqualTo(1);
    assertThat(service.moderate("j2ee", 1, 1, null, approvedVersion)).isFalse();
    assertThat(mapper.getVersion(1)).isEqualTo(approvedVersion);
    assertThat(service.moderate("j2ee", 1, 0, "확인 후 변경", approvedVersion)).isTrue();
    assertThat(mapper.getVersion(1)).isEqualTo(approvedVersion + 1);
  }

  @Test
  void detailIncludesModerationAndRequiresAdmin() {
    jdbc.update("insert into adminuser(userid) values ('j2ee')");
    AdminReviewService service = new AdminReviewService(mapper,
        new org.mybatis.jpetstore.service.AdminAccessService(accessMapper));
    assertThat(service.getReview("j2ee", 1).getStatus()).isEqualTo("PENDING");
    service.moderate("j2ee", 1, 1, null, 0L);
    assertThat(service.getReview("j2ee", 1).getVersion()).isEqualTo(1L);
    assertThat(service.getReview("j2ee", 1).getStatus()).isEqualTo("APPROVED");
    assertThatThrownBy(() -> service.getReview("ACID", 1)).isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> service.getReview("j2ee", 999999)).isInstanceOf(ResponseStatusException.class);
  }
}

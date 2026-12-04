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
package org.mybatis.jpetstore.web.configuration;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import javax.servlet.annotation.WebListener;

/**
 * JS/CSS 캐시 무효화용 버전 값. 앱이 (재)배포될 때마다 바뀌며 JSP 에서 {@code ?v=${applicationScope.assetVersion}} 으로 쓴다.
 * <p>
 * 재현 가능 빌드(project.build.outputTimestamp) 때문에 정적 파일의 Last-Modified 가 항상 같아서, 버전 값 없이는 브라우저가 예전 JS 를 계속 캐시에서 쓴다.
 */
@WebListener
public class AssetVersionListener implements ServletContextListener {

  public static final String ATTRIBUTE = "assetVersion";

  @Override
  public void contextInitialized(ServletContextEvent sce) {
    sce.getServletContext().setAttribute(ATTRIBUTE, Long.toString(System.currentTimeMillis(), 36));
  }

  @Override
  public void contextDestroyed(ServletContextEvent sce) {
    // nothing to clean up
  }
}

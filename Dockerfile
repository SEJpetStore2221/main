#
#    Copyright 2010-2026 the original author or authors.
#
#    Licensed under the Apache License, Version 2.0 (the "License");
#    you may not use this file except in compliance with the License.
#    You may obtain a copy of the License at
#
#       https://www.apache.org/licenses/LICENSE-2.0
#
#    Unless required by applicable law or agreed to in writing, software
#    distributed under the License is distributed on an "AS IS" BASIS,
#    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
#    See the License for the specific language governing permissions and
#    limitations under the License.
#

# 1단계: WAR 빌드
# 테스트는 Testcontainers(도커 필요)라 이미지 빌드 중에는 돌릴 수 없으므로 건너뛴다. 테스트는 호스트에서 ./mvnw test
FROM eclipse-temurin:17-jdk AS build
WORKDIR /usr/src/myapp
COPY . .
# 캐시 마운트: 받은 라이브러리를 다음 빌드에서 재사용한다(첫 빌드는 오래 걸림)
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B package -DskipTests -Dlicense.skip=true

# 2단계: Tomcat 9 (javax.servlet 4.0) 에 배포. http://localhost:8080/jpetstore
FROM tomcat:9.0-jdk17-temurin
RUN rm -rf /usr/local/tomcat/webapps/*
# 앱 밖 주소(예: /, /manager)의 Tomcat 기본 오류 화면에서도 서버 버전과 오류 내용을 숨긴다
RUN sed -i 's#</Host>#  <Valve className="org.apache.catalina.valves.ErrorReportValve" showReport="false" showServerInfo="false" />\n      </Host>#' /usr/local/tomcat/conf/server.xml \
 && grep -q 'showServerInfo="false"' /usr/local/tomcat/conf/server.xml
COPY --from=build /usr/src/myapp/target/jpetstore.war /usr/local/tomcat/webapps/jpetstore.war
EXPOSE 8080

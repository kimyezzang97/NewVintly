# 실행 전용 경량 JRE 이미지 (PRD / DEV 공용)
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# 타임존 설정 (한국 시간)
ENV TZ=Asia/Seoul \
    SPRING_PROFILES_ACTIVE=prd \
    JAVA_OPTS="-Xms512m -Xmx1024m"

# 업로드/로그 마운트 포인트 생성
RUN mkdir -p /app/uploads/images /app/logs

# bootJar 산출물 복사 (build.gradle에서 plain jar 비활성화 + 로컬 잔여 -plain.jar 회피)
COPY build/libs/*-SNAPSHOT.jar /app/app.jar

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health | grep -q '"status":"UP"' || exit 1

# exec로 java를 PID 1로 실행해 Docker SIGTERM(graceful shutdown) 정상 수신
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Dspring.profiles.active=$SPRING_PROFILES_ACTIVE -jar /app/app.jar"]

# syntax=docker/dockerfile:1
# Build nhiều tầng: tầng build có JDK + Maven, tầng chạy chỉ có JRE và ứng dụng (image nhỏ, ít lỗ hổng hơn).
# Phiên bản image được ghim (không dùng tag latest) để build lặp lại được và Trivy quét đúng image (ADR 0005).

# ---------- Tầng 1: build ----------
FROM eclipse-temurin:27.0.1.1_4-jdk-alpine AS build
WORKDIR /workspace

# Tải dependency trước, tách khỏi mã nguồn → đổi code không phải tải lại dependency (tận dụng cache của Docker)
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline

COPY src/ src/
# Test không chạy ở đây: test tích hợp cần Docker (Testcontainers) và đã chạy trong CI trước khi build image.
RUN ./mvnw -B -q package -DskipTests \
 && cp target/*.jar app.jar \
 && java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

# ---------- Tầng 2: chạy ----------
FROM eclipse-temurin:27.0.1.1_4-jre-alpine

# Cập nhật các gói hệ điều hành lên bản vá mới nhất của Alpine: image Temurin có thể chậm hơn bản vá vài ngày
# (Trivy phát hiện busybox/openssl có lỗ hổng HIGH đã có bản vá). Đổi lại: hai lần build cách nhau có thể ra image
# hơi khác nhau — chấp nhận vì ưu tiên bảo mật. Chạy bằng user không phải root (threat model 3.6).
RUN apk upgrade --no-cache \
 && addgroup -S app && adduser -S -G app -u 10001 app
WORKDIR /app

# Chép theo lớp: dependency ít đổi nằm ở lớp dưới, code ứng dụng hay đổi nằm ở lớp trên cùng
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

USER 10001
EXPOSE 8080
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]

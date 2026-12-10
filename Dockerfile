# 1. Build mərhələsi
#  maven:3.8.5 əvəzinə daha yeni 3.9 + Temurin 17
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

#  əvvəl yalnız pom.xml kopyalanır, asılılıqlar ayrıca qatda keşlənir.
# Kod dəyişəndə asılılıqlar yenidən yüklənmir.
COPY pom.xml .

# Maven üçün yaddaş limiti təyin edir (Render Free Tier üçün)
ENV MAVEN_OPTS="-Xmx300m"

RUN mvn -B dependency:go-offline
# yalnız mənbə kodu kopyalanır
COPY src ./src

# Layihəni yığır (Testləri atlayır)
RUN mvn clean package -DskipTests -B

# 2. Run mərhələsi
# jdk əvəzinə jre (daha kiçik image)
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

#  root əvəzinə adi istifadəçi ilə işləmək
RUN addgroup -S app && adduser -S app -G app

# Jar faylını kopyalayır
COPY --from=build /app/target/*.jar app.jar

USER app

# Port
EXPOSE 8080

# Başlatmaq
# JVM heap container yaddaşının 75%-i ilə məhdudlaşır (OOM riskini azaldır)
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
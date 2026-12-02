# Aşama 1: WAR dosyasını derler (testler CI'da koşuyor, imaj derlemesinde atlanır).
FROM eclipse-temurin:21-jdk AS derleme
WORKDIR /uygulama
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q dependency:go-offline
COPY src/ src/
RUN ./mvnw -q -DskipTests package

# Aşama 2: WAR'ı Apache Tomcat'e (Application Server) yayınlar.
# Spring Boot 4 / Spring 7 Servlet 6.1 gerektirir, bu yüzden Tomcat 11 kullanılır.
FROM tomcat:11.0-jre21
RUN rm -rf /usr/local/tomcat/webapps/*
COPY --from=derleme /uygulama/target/service-appointment-*.war /usr/local/tomcat/webapps/ROOT.war
EXPOSE 8080

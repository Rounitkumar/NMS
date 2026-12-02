FROM eclipse-temurin:21-jdk-alpine
WORKDIR /app
COPY backend ./backend
COPY frontend ./frontend
RUN mkdir -p backend/out && javac -d backend/out backend/src/nms/*.java
EXPOSE 8080
CMD ["java", "-Dnms.baseDir=.", "-cp", "backend/out", "nms.Main"]

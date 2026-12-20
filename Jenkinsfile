pipeline {
  agent any
  options { timestamps(); disableConcurrentBuilds() }
  environment {
    COMPOSE_FILE = 'docker-compose.yml'
  }
  stages {
    stage('Build Java artifacts') {
      steps {
        sh 'sh ./discovery-service/mvnw -f discovery-service/pom.xml -DskipTests package'
        sh 'sh ./customer-service/mvnw -f customer-service/pom.xml -DskipTests package'
        sh 'sh ./ebank-service/mvnw -f ebank-service/pom.xml -DskipTests package'
        sh 'sh ./gateway-service/mvnw -f gateway-service/pom.xml -DskipTests package'
        sh 'sh ./credit-service/mvnw -f credit-service/pom.xml -DskipTests package'
        sh 'sh ./notification-service/mvnw -f notification-service/pom.xml -DskipTests package'
        sh 'sh ./ebank-bot/mvnw -f ebank-bot/pom.xml -DskipTests package'
      }
    }
    stage('Build and start stack') {
      steps {
        withCredentials([
          string(credentialsId: 'groq-api-key', variable: 'GROQ_API_KEY'),
          string(credentialsId: 'telegram-token', variable: 'TELEGRAM_TOKEN'),
          string(credentialsId: 'discord-token', variable: 'DISCORD_TOKEN'),
          string(credentialsId: 'telegram-mcp-token', variable: 'TELEGRAM_MCP_TOKEN')
        ]) {
          sh 'docker compose build'
          sh 'docker compose up -d --wait'
        }
      }
    }
  }
  post {
    always { sh 'docker compose ps' }
  }
}

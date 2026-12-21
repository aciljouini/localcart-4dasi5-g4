#!/bin/bash

echo "🚀 Démarrage du Custom Order Service (MS4)..."
echo ""
echo "Vérification des prérequis..."

# Vérifier Eureka
if nc -z localhost 8761 2>/dev/null; then
    echo "✅ Eureka Server est accessible sur le port 8761"
else
    echo "❌ Eureka Server n'est PAS accessible sur le port 8761"
    echo "   Veuillez démarrer Eureka Server d'abord"
    exit 1
fi

# Vérifier MySQL
if nc -z localhost 3306 2>/dev/null; then
    echo "✅ MySQL est accessible sur le port 3306"
else
    echo "❌ MySQL n'est PAS accessible sur le port 3306"
    echo "   Veuillez démarrer MySQL d'abord"
    exit 1
fi

# Vérifier RabbitMQ (optionnel)
if nc -z localhost 5672 2>/dev/null; then
    echo "✅ RabbitMQ est accessible sur le port 5672"
else
    echo "⚠️  RabbitMQ n'est PAS accessible sur le port 5672"
    echo "   Le service démarrera sans RabbitMQ (fonctionnalités asynchrones désactivées)"
fi

echo ""
echo "🔨 Build du projet..."
./mvnw clean package -DskipTests

if [ $? -eq 0 ]; then
    echo ""
    echo "✅ Build réussi!"
    echo ""
    echo "🚀 Démarrage de l'application..."
    echo "   - Port: 8084"
    echo "   - Context: /customOrder"
    echo "   - Swagger UI: http://localhost:8084/customOrder/swagger-ui.html"
    echo ""
    java -jar target/custom-order-service-0.0.1-SNAPSHOT.jar
else
    echo ""
    echo "❌ Échec du build"
    exit 1
fi

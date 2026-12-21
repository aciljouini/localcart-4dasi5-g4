# 🚀 Guide de démarrage - Custom Order Service (MS4)

## Prérequis

Avant de démarrer le service, assurez-vous que les services suivants sont démarrés :

### 1. ✅ Eureka Server (OBLIGATOIRE)
- Port : **8761**
- URL : http://localhost:8761
- **Le service ne peut pas démarrer sans Eureka**

### 2. ✅ MySQL (OBLIGATOIRE)
- Port : **3306**
- Base de données : `customOrder` (créée automatiquement)
- Username : `root`
- Password : (vide ou celui configuré)

### 3. ⚠️ RabbitMQ (OPTIONNEL)
- Port : **5672**
- Username : `guest`
- Password : `guest`
- Note : Le service peut démarrer sans RabbitMQ mais les fonctionnalités asynchrones seront désactivées

## Méthode 1 : Avec le script (RECOMMANDÉ)

```bash
./start-service.sh
```

Le script va :
1. Vérifier que Eureka et MySQL sont disponibles
2. Builder le projet
3. Démarrer l'application

## Méthode 2 : Avec Maven

```bash
./mvnw clean spring-boot:run
```

## Méthode 3 : Avec IntelliJ IDEA

1. Ouvrez le projet dans IntelliJ
2. Trouvez le fichier `CustomOrderServiceApplication.java`
3. Cliquez sur le bouton vert ▶️ à gauche de la classe
4. Sélectionnez "Run CustomOrderServiceApplication"

## Méthode 4 : Avec le JAR

```bash
# Build d'abord
./mvnw clean package -DskipTests

# Puis exécuter
java -jar target/custom-order-service-0.0.1-SNAPSHOT.jar
```

## Vérification du démarrage

### 1. Vérifier les logs
Vous devriez voir dans les logs :
```
Started CustomOrderServiceApplication in X.XXX seconds
```

### 2. Vérifier l'enregistrement dans Eureka
Ouvrez http://localhost:8761 dans votre navigateur.

Vous devriez voir **CUSTOM-ORDER-SERVICE** dans la liste des instances enregistrées.

### 3. Vérifier l'API
Ouvrez http://localhost:8084/customOrder/swagger-ui.html

Vous devriez voir la documentation Swagger de l'API.

### 4. Vérifier le endpoint de santé
```bash
curl http://localhost:8084/customOrder/actuator/health
```

Réponse attendue :
```json
{"status":"UP"}
```

## Ports utilisés

- **8084** : Port du service custom-order-service
- **8761** : Eureka Server (prérequis)
- **3306** : MySQL (prérequis)
- **5672** : RabbitMQ (optionnel)

## Problèmes courants

### Le service ne démarre pas

**Erreur : Connection refused to Eureka**
```
Solution : Démarrez Eureka Server sur le port 8761
```

**Erreur : Unable to connect to MySQL**
```
Solution : 
1. Démarrez MySQL
2. Vérifiez le username/password dans application.properties
3. Vérifiez que MySQL est accessible sur localhost:3306
```

**Erreur : Port 8084 already in use**
```
Solution : 
1. Arrêtez l'application qui utilise le port 8084
2. Ou changez le port dans application.properties
```

### Le service ne s'enregistre pas dans Eureka

1. Vérifiez que `@EnableDiscoveryClient` est présent dans la classe principale
2. Vérifiez la configuration Eureka dans `application.properties`
3. Regardez les logs pour des erreurs de connexion
4. Attendez 30 secondes (temps de registration)

### RabbitMQ non disponible

Si RabbitMQ n'est pas démarré :
- Le service peut quand même démarrer (les beans RabbitMQ sont commentés)
- Les fonctionnalités asynchrones ne seront pas disponibles
- Pour activer RabbitMQ : démarrez-le et décommentez la configuration dans `pom.xml` et `RabbitMQConfig.java`

## Arrêt du service

### Si démarré depuis le terminal
Appuyez sur `Ctrl + C`

### Si démarré depuis IntelliJ
Cliquez sur le bouton carré rouge ⏹️ dans l'onglet Run

### Pour tuer le processus
```bash
# Trouver le PID
lsof -i :8084

# Tuer le processus
kill -9 <PID>
```

## Logs

Les logs sont affichés dans la console. Niveau de log configuré :
- Application : DEBUG
- Hibernate SQL : DEBUG

Pour modifier le niveau de log, éditez `application.properties` :
```properties
logging.level.tn.esprit.customorderservice=INFO
```

## URLs utiles une fois démarré

- **Swagger UI** : http://localhost:8084/customOrder/swagger-ui.html
- **OpenAPI JSON** : http://localhost:8084/customOrder/v3/api-docs
- **Actuator Health** : http://localhost:8084/customOrder/actuator/health
- **Eureka Dashboard** : http://localhost:8761

## Prochaines étapes après démarrage

1. ✅ Vérifier que le service apparaît dans Eureka
2. ✅ Ouvrir Swagger UI pour voir la documentation API
3. ⏳ Implémenter les services métier (RequestService, QuoteService)
4. ⏳ Implémenter les contrôleurs REST
5. ⏳ Tester les endpoints

---

**Développé par** : Nouha Bessadok  
**Microservice** : MS4 - Custom Order Service  
**Version** : 0.0.1-SNAPSHOT

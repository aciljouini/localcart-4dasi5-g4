# 🚨 INSTRUCTIONS IMMÉDIATES - Comment voir le service dans Eureka

## Le problème
Votre service **N'EST PAS DÉMARRÉ**, c'est pourquoi il n'apparaît pas dans Eureka.

Compiler le code ≠ Démarrer le service

## La solution (3 options)

### ⚡ OPTION 1 : Depuis IntelliJ (LE PLUS SIMPLE)

1. Dans IntelliJ, ouvrez le fichier :
   ```
   src/main/java/tn/esprit/customorderservice/CustomOrderServiceApplication.java
   ```

2. Cliquez sur le **bouton vert ▶️** à gauche de la ligne :
   ```java
   public class CustomOrderServiceApplication {
   ```

3. Sélectionnez **"Run 'CustomOrderServiceApplication'"**

4. Attendez 10-20 secondes

5. Ouvrez http://localhost:8761 → Vous verrez **CUSTOM-ORDER-SERVICE** !

---

### 🖥️ OPTION 2 : Depuis le terminal (avec le script)

1. Ouvrez un terminal dans le dossier du projet

2. Exécutez :
   ```bash
   ./start-service.sh
   ```

3. Attendez le message "Started CustomOrderServiceApplication"

4. Ouvrez http://localhost:8761 → Vous verrez **CUSTOM-ORDER-SERVICE** !

---

### 📦 OPTION 3 : Avec Maven

1. Dans le terminal :
   ```bash
   ./mvnw spring-boot:run
   ```

2. Attendez le message de démarrage

3. Ouvrez http://localhost:8761 → Vous verrez **CUSTOM-ORDER-SERVICE** !

---

## ✅ Comment vérifier que ça marche ?

### 1. Dans les logs, vous verrez :
```
Registering application CUSTOM-ORDER-SERVICE with eureka
...
Started CustomOrderServiceApplication in X.XXX seconds
```

### 2. Sur Eureka (http://localhost:8761)
Vous verrez dans "Instances currently registered with Eureka" :
```
CUSTOM-ORDER-SERVICE  n/a (1)  (1)  UP (1) - ...
```

### 3. Test direct de l'API
```bash
curl http://localhost:8084/customOrder/actuator/health
```

Réponse :
```json
{"status":"UP"}
```

---

## ⚠️ Si ça ne marche pas

### Erreur : MySQL connection failed
**Solution** : Démarrez MySQL sur le port 3306

### Erreur : Eureka connection refused
**Solution** : Démarrez Eureka Server sur le port 8761

### Le service démarre mais n'apparaît pas dans Eureka
**Solution** : Attendez 30 secondes (temps de registration)

---

## 🎯 Résumé

**MAINTENANT** :
1. Ouvrez `CustomOrderServiceApplication.java` dans IntelliJ
2. Cliquez sur le bouton vert ▶️
3. Attendez 20 secondes
4. Rafraîchissez http://localhost:8761

**VOUS VERREZ VOTRE SERVICE ! 🎉**

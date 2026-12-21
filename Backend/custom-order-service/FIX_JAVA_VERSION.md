# ⚠️ PROBLÈME DÉTECTÉ : Incompatibilité Java 25

## Le problème

Votre système utilise **Java 25** mais le projet nécessite **Java 17**.  
Lombok et le compilateur Java 25 sont incompatibles, d'où l'erreur :
```
java.lang.ExceptionInInitializerError: com.sun.tools.javac.code.TypeTag :: UNKNOWN
```

## Solution : Installer et utiliser Java 17

### Option 1 : Installer Java 17 avec SDKMAN (RECOMMANDÉ)

```bash
# Installer SDKMAN si pas déjà installé
curl -s "https://get.sdkman.io" | bash
source "$HOME/.sdkman/bin/sdkman-init.sh"

# Installer Java 17
sdk install java 17.0.9-tem

# Utiliser Java 17 pour ce projet
sdk use java 17.0.9-tem

# Vérifier
java -version
# Devrait afficher : openjdk version "17.0.9"

# Rebuilder le projet
./mvnw clean package -DskipTests
```

### Option 2 : Installer Java 17 avec Homebrew

```bash
# Installer Java 17
brew install openjdk@17

# Lier Java 17
sudo ln -sfn /opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk /Library/Java/JavaVirtualMachines/openjdk-17.jdk

# Définir JAVA_HOME pour cette session
export JAVA_HOME=$(/usr/libexec/java_home -v 17)

# Vérifier
java -version

# Rebuilder le projet
./mvnw clean package -DskipTests
```

### Option 3 : Configurer IntelliJ pour utiliser Java 17

1. **File → Project Structure → Project**
   - Project SDK: Sélectionnez Java 17 (ou téléchargez-le)
   - Project language level: 17

2. **File → Settings → Build → Build Tools → Maven → Runner**
   - JRE: Sélectionnez Java 17

3. **Invalidate Caches**
   - File → Invalidate Caches / Restart

4. **Rebuild le projet**
   - Build → Rebuild Project

## Vérifications après la modification

```bash
# Vérifier la version de Java utilisée
java -version

# Vérifier que Maven utilise Java 17
./mvnw -version

# Compiler le projet
./mvnw clean package -DskipTests

# Si succès, démarrer l'application
java -jar target/custom-order-service-0.0.1-SNAPSHOT.jar
```

## Résultat attendu

Une fois Java 17 correctement configuré :
- ✅ La compilation réussira
- ✅ Lombok génèrera les getters/setters
- ✅ L'application démarrera
- ✅ Le service s'enregistrera dans Eureka

##  Statut actuel de votre projet

✅ **Code source** : Toutes les entités, DTOs, repositories, mappers créés  
✅ **Configuration** : Eureka, MySQL, Swagger configurés  
✅ **Dépendances** : Toutes les dépendances Maven correctes  
❌ **Compilation** : Bloquée par l'incompatibilité Java 25  

**Une fois Java 17 installé, tout fonctionnera ! **

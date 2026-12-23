# notED

Application mobile native (**iOS/iPadOS** puis **Android**) minimaliste et sans publicité pour consulter les notes et moyennes d'EcoleDirecte (y compris lorsqu'elles sont masquées par l'établissement) et simuler de futures notes.

Identifiant de bundle / package : `app.noted.client`

## Structure du monorepo

- **`/shared`** — Cœur métier **Kotlin Multiplatform (KMP)** :
  - Client API EcoleDirecte v3 (`Ktor` + `kotlinx.serialization`, flux `gtk=1` / `X-Gtk`, double authentification QCM Base64, comptes Élève & Famille).
  - Stockage sécurisé (`cn` / `cv` dans le Keychain iOS / Keystore Android via `multiplatform-settings`) et cache hors ligne du dernier JSON valide.
  - Moteur de calcul des moyennes déterministe (normalisation `/20`, statuts exclus, sous-matières, moyenne de classe, simulateur « Et si… », calculateur d'objectif).
  - Export JSON brut anonymisé & profil de démo intégré (collégien, 3 trimestres).
  - Tests unitaires dans `commonTest`.
- **`/iosApp`** — Application native **SwiftUI** (**Liquid Glass**, iOS/iPadOS 26+). *Priorité actuelle : iPhone.*
- **`/androidApp`** — Application native **Jetpack Compose** (**Material 3 Expressive**, Compose Material 3 `1.5.0+`). *En attente : démarrera une fois la version iPhone terminée.*

## Configuration actuelle (focus iPhone)

La cible Android du module `/shared` est désactivable via `noted.enableAndroid=false` dans `gradle.properties` afin de compiler le `.xcframework` iOS et exécuter les tests JVM sans installer Android SDK dès maintenant.

## Prérequis pour compiler `/shared`

1. **JDK 21** (ex. Eclipse Temurin 21).
2. **Xcode** (installé : `27.2`).
3. Générer le Gradle Wrapper (`gradle wrapper --gradle-version 8.12`) une fois Gradle ou un JDK disponible, puis lancer :
   - `./gradlew :shared:jvmTest` (tests unitaires)
   - `./gradlew :shared:assembleNotEdSharedReleaseXCFramework` (build du framework iOS)

Voir [SPEC.md](SPEC.md) pour le cahier des charges complet.

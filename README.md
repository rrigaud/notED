<p align="center">
  <img src="iosApp/notED/Assets.xcassets/AppIcon.appiconset/AppIcon.png" alt="Icône notED" width="128" style="border-radius: 28px;" />
</p>

<h1 align="center">not<span style="color:#DC2626;">ED</span></h1>

<p align="center">
  <strong>Moyennes &amp; Notes pour EcoleDirecte</strong><br />
  Une application native <strong>iOS/iPadOS</strong> (et prochainement <strong>Android</strong>), minimaliste, sans publicité et respectueuse de la vie privée.
</p>

<p align="center">
  <img alt="Licence MIT" src="https://img.shields.io/badge/licence-MIT-blue.svg" />
  <img alt="Kotlin Multiplatform" src="https://img.shields.io/badge/KMP-2.4.21-7F52FF.svg" />
  <img alt="SwiftUI Liquid Glass" src="https://img.shields.io/badge/SwiftUI-Liquid%20Glass-red.svg" />
  <img alt="Zéro pub · Zéro tracking" src="https://img.shields.io/badge/pub%20%2F%20tracking-0-16A34A.svg" />
</p>

---

## Confidentialité & Transparence

Le code source de **notED** est public sous licence **MIT** afin que n'importe quel élève, parent ou enseignant puisse vérifier son fonctionnement :

- **Aucun serveur tiers** : l'application communique directement avec l'API d'EcoleDirecte (`api.ecoledirecte.com/v3`).
- **Identifiants chiffrés en local** : identifiant, mot de passe et jetons de double authentification (`cn` / `cv`) sont stockés uniquement dans le **Keychain iOS** (et ultérieurement le **Keystore Android**).
- **Mode démo intégré** : bouton *« Tester avec un profil exemple »* pour découvrir l'app sans identifiant scolaire.
- **Export diagnostic anonymisé** : possibilité d'exporter le JSON brut sans nom, prénom, identifiant ni commentaires pour calibrer les règles de calcul.

---

## Fonctionnalités

### Gratuit (sans publicité — toute l'année en cours + fratrie)
- **Connexion simple & QCM de sécurité** (double authentification Base64 mémorisée).
- **Multi-enfants / fratrie** sur un compte Parent (sélecteur rapide en haut de l'écran).
- **Périodes dynamiques** : s'adapte automatiquement aux établissements en **trimestres** (`T1 / T2 / T3`) et en **semestres** (`S1 / S2`) + vue **Année**.
- **Bilan unifié** :
  - Graphe **toile d'araignée** avec anneau central dédié (moyenne générale toujours lisible) et écart coloré avec la classe.
  - **Courbe d'évolution** de la moyenne générale et **histogramme compact** dès la 2e période.
  - **3 dernières notes** + historique complet **« Toutes les notes »** (avec séparateurs en pointillés en vue *Année*).
- **Barres « bulle BD + droite graduée »** sur les moyennes et évaluations (`min` → `moy` → `max` de la classe).
- **4 thèmes gratuits** : *Natif (auto)*, *Clair*, *Sombre* et *Évaluation* (papier à carreaux, marge rouge et entourage à main levée).

### Pack Pro (`0,99 €` — achat unique à vie)
- **Simulateur « Et si… »** : ajoute une future note (barème `/10` ou `/20`, coefficient) et visualise l'impact immédiat sur la matière **et** sur la moyenne générale.
- **Calculateur d'objectif** : calcule la note exacte à obtenir pour atteindre une moyenne cible (**Matière** ou **Générale**).
- **8 thèmes créatifs** *(aperçu live gratuit de 20 s)* : *Néon Rose*, *Néon Bleu*, *Surligneur Jaune*, *Surligneur Vert*, *Surligneur Rose*, *Tableau noir*, *Carton kraft*, *Rétro*.
- **Icônes d'app assorties** aux thèmes.
- **Archives multi-années** (comparaison entre années + import/export `.json`).
- **Widgets iOS/Android** (moyenne générale + dernière note).
- **Mode Brevet** (projection « Et si… » pour les 3e).

---

## Architecture du monorepo

```text
notED/
├── shared/       # Cœur métier Kotlin Multiplatform (API EcoleDirecte, QCM, Keychain, calculateur, tests)
├── iosApp/       # Application native SwiftUI (Liquid Glass, iOS/iPadOS 26+, StoreKit 2) — priorité actuelle
└── androidApp/   # Application native Jetpack Compose (Material 3 Expressive) — après la version iPhone
```

- **Bundle ID / Package :** `app.noted.client`
- **Produit StoreKit / Play Billing :** `noted_pro_lifetime` (non consommable, achat unique, gestion de l'approbation parentale `pending` / Family Link).

---

## Compiler en local

### Prérequis
- macOS avec **Xcode 27.2+** (ou 16+)
- **JDK 21** (ex. Eclipse Temurin)

### 1. Tests unitaires & framework KMP (`/shared`)
```bash
./gradlew :shared:jvmTest
./gradlew :shared:assembleNotEdSharedDebugXCFramework
```

### 2. Application iPhone (`/iosApp`)
1. Ouvrir `iosApp/notED.xcodeproj` dans Xcode.
2. Pour tester sur iPhone physique via USB : sélectionner votre **Personal Team** Apple dans *Signing & Capabilities*.
3. *(Optionnel)* Pour tester l'achat `0,99 €` en local : *Edit Scheme → Run → Options → StoreKit Configuration* → choisir `notED.storekit`.
4. Lancer **Run** (`⌘R`).

---

## Documentation & Licence

- Cahier des charges complet : [SPEC.md](SPEC.md)
- Distribué sous licence **[MIT](LICENSE)**.

# SNCF NoConnect — prototype 0.1.0

L'application porte provisoirement le nom affiché « Mes billets ». Projet indépendant, non affilié à SNCF.\n\nPrototype Android natif écrit en Kotlin et Jetpack Compose. Son objectif est de
valider la consultation hors connexion de réservations et d'images de billets
à partir d'un export JSON. Ce n'est pas un client SNCF Connect opérationnel.

## Démarrer

Prérequis de ce prototype : Android Studio, Android SDK 35, JDK 17 et Gradle 8.9.
Les versions Gradle/AGP/Kotlin/Compose sont épinglées à une combinaison de
départ, non choisie pour être la plus récente.

Le wrapper Gradle n'est pas fourni : avec Gradle 8.9 installé localement :

```bash
gradle wrapper --gradle-version 8.9
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Ouvrir ensuite ce dossier dans Android Studio, synchroniser Gradle et lancer
l'application sur un émulateur ou un téléphone (Android 8.0 minimum).

Le téléchargement initial des dépendances nécessite Internet. L'application
elle-même ne demande aucune permission Internet.

## Parcours de validation

1. Installer l'application et charger l'exemple fictif, dont l'image comporte
   la mention NON VALABLE et n'est pas un code-barres scannable.
2. Ouvrir le billet de démonstration ; vérifier le détail et l'image.
3. Fermer puis relancer l'application en mode avion : le voyage doit rester visible.
4. Si vous possédez un export JSON légitimement obtenu de vos propres voyages,
   sélectionner « Importer une réservation JSON » dans le sélecteur de fichiers.
   Le fichier reste sur le téléphone. La taille d'entrée est limitée à 10 Mio.
5. Réimporter la même réservation : elle doit remplacer la version précédemment
   importée et non créer un doublon.
6. Effacer les réservations via la commande dédiée si nécessaire.

Ne publiez ni export réel, ni référence de réservation, ni URL PDF personnelle,
ni code-barres, ni cookie ou clé de session. Le dépôt ne contient que des données
fictives. Les fichiers de stockage restent privés à l'application ; la sauvegarde
Android est désactivée. Le stockage n'est cependant pas chiffré par l'application.

## Structure

```text
app/src/main/java/fr/mesbillets/
  domain/       Reservation, Journey, Ticket
  application/ Ports d'import et de stockage + cas d'utilisation
  adapter/      Adaptateur JSON SNCF et stockage atomique privé
  ui/           Activité et interface Compose
```

Pour garder la preuve de concept petite, les frontières hexagonales sont des
packages et interfaces dans un seul module Gradle. Le domaine ne dépend pas
d'Android. Les versions futures pourront introduire des modules séparés et Room
si la persistance devient plus complexe.

## Périmètre et limites

- Import en lecture seule de l'enveloppe JSON observée (trips, passedTrips,
  outwardJourneys, inwardJourneys, ticketing).
- Conservation des informations de trajet et de l'image PNG Base64 originale.
  Un PNG absent ou dont la signature est invalide est traité comme indisponible.
- Conservation du lien PDF uniquement : aucun téléchargement PDF dans ce prototype.
- Pas de contrôle de validité ni d'actualisation des réservations ; les données
  sont un instantané à la date d'import. Ne pas utiliser une réservation modifiée
  ou annulée comme titre de transport.
- Aucune connexion directe au BFF SNCF, aucun identifiant embarqué, aucune
  télémétrie. Un futur adaptateur réseau dépendra de modalités d'accès autorisées.
- Ne pas utiliser la démo comme titre de transport. Les billets réels n'ont pas
  été testés auprès d'un contrôleur.
- Tests JUnit écrits pour le parseur, l'absence de billet, l'image malformée,
  la réimportation et le rejet d'un format inconnu. Le SDK Android, Gradle et
  le compilateur Kotlin ne sont pas présents dans l'environnement de création :
  compilation et exécution des tests restent à réaliser sur un poste équipé.

## Suite

1. Compiler, installer et valider le cycle import / relance / mode avion.
2. Ajouter la prise en charge des PDF locaux et leur consultation hors ligne.
3. Choisir un mécanisme d'import des réservations compatible avec les
   autorisations SNCF, sans dépendance aux services publicitaires.
4. Envisager la synchronisation et la migration vers Room.

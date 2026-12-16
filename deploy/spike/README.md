# Essai local de la recette Lootopia

Le prototype démarre le site React, l'API Spring Boot et PostgreSQL dans Docker. Nginx sert le site et transmet `/api/*` à l'API sur la même origine. Le port web écoute sur la boucle locale. L'API et la base sont accessibles entre conteneurs.

## Lancer et vérifier

Avec Docker, Compose v2.17 ou plus récent, Bash, curl, OpenSSL et les deux dépôts à jour, lancer depuis la racine du backend. Par défaut, le frontend se trouve dans le dépôt voisin `../lootopia-frontend`. Pour un autre emplacement, exporter `SPIKE_FRONTEND_DIR` avec un chemin absolu.

```bash
export SPIKE_DB_PASSWORD="$(openssl rand -hex 24)"
export SPIKE_JWT_SECRET="$(openssl rand -base64 48)"
export SPIKE_PORT=8088
docker compose -p lootopia-spike -f deploy/spike/compose.yaml up -d --build --wait
bash deploy/spike/smoke.sh
```

Ouvrir `http://localhost:8088`. Le test vérifie la page React, l'accès à l'API sur `/api` et une inscription fictive qui exerce les migrations et la connexion à PostgreSQL. Il crée un nouveau compte de test à chaque exécution. Garder le même mot de passe tant que le volume de la base existe. Le changement de la variable ne change pas le mot de passe d'une base déjà initialisée.

Pour arrêter les conteneurs en conservant la base locale :

```bash
docker compose -p lootopia-spike -f deploy/spike/compose.yaml down
```

## Sauvegarde et essai de restauration

Sur le prototype en cours d'exécution, exporter la base dans un fichier local. La restauration d'essai doit se faire dans une base distincte et vide.

```bash
docker compose -p lootopia-spike -f deploy/spike/compose.yaml exec -T db \
  pg_dump -U lootopia -Fc lootopia > lootopia-spike.dump
docker compose -p lootopia-spike -f deploy/spike/compose.yaml exec -T db \
  createdb -U lootopia lootopia_restore
docker compose -p lootopia-spike -f deploy/spike/compose.yaml exec -T db \
  pg_restore --exit-on-error -U lootopia -d lootopia_restore < lootopia-spike.dump
docker compose -p lootopia-spike -f deploy/spike/compose.yaml exec -T db \
  psql -U lootopia -d lootopia_restore -c 'SELECT count(*) FROM users;'
```

Le fichier de sauvegarde contient les données de la base. Le tenir hors du dépôt. Avant une livraison sur le serveur école, documenter l'emplacement des sauvegardes, leur rétention, leur protection et la restauration sur le serveur cible.

## Suite sur le serveur école

[ADR-008](../../docs/adr/0008-recette-serveur-ecole.md) décrit la cible. L'essai local construit les images depuis les sources et utilise HTTP sur la boucle locale. LOOT-349 doit vérifier le vrai nom DNS, la terminaison HTTPS, l'accès depuis le réseau prévu et la récupération des images versionnées.

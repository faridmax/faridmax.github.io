# R8 — règles de l'application.
# Les règles kotlinx.serialization du modèle sauvegardé viennent de data/consumer-rules.pro.
# Koin (sans réflexion), Compose, DataStore et les coroutines fournissent leurs propres règles.

# Traces de crash lisibles (fichier mapping.txt à conserver pour chaque version publiée).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

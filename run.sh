#!/bin/bash

echo "==================================="
echo " Compilation du projet Sokoban... "
echo "==================================="
javac -cp src -d out $(find src -name "*.java")

if [ $? -eq 0 ]; then
    echo "Compilation réussie ! Lancement de l'IA..."
    echo "==================================="
    # On lance la version sans arguments (qui charge Original.txt) ou avec argument (ex: Minicosmos)
    if [ -z "$1" ]; then
        java -cp out:res Sokoban
    else
        java -cp out:res Sokoban $1
    fi
else
    echo "Erreur lors de la compilation."
fi

# Sokoban AI Solver

A high-performance Artificial Intelligence agent built in Java capable of autonomously solving complex Sokoban puzzles. This project implements a robust Model-View-Controller (MVC) architecture and features an optimized A* (A-Star) search algorithm.

## Features
- **MVC Architecture:** Clean separation of concerns between game logic, graphical user interface, and user input.
- **High-Performance A* Solver:** Navigates large search spaces using memory-efficient iterative node expansion.
- **Zero-Allocation BFS Heuristics:** Uses preallocated 1D arrays for breadth-first search logic, avoiding Java Garbage Collection overhead.
- **Optimal Target Matching:** Bipartite matching with branch-and-bound pruning to efficiently pair boxes with reachable targets.
- **Advanced Deadlock Detection:**
  * 2x2 unmovable block pruning (boxes/walls).
  * Corner trap detection.
  * Continuous "Dead Edge" (Ligne Morte) recognition to prune inherently unsolvable branches.
- **Custom State Hashing:** Exact grid state hashing via a custom `Etat` object to guarantee $O(1)$ collision-free node lookup.

## Algorithmic Approach
Sokoban is known to be PSPACE-complete. To tackle this, the AI utilizes advanced strategies:
1. The solver isolates the "Canonical Position" of the pusher (validating reachable zones without moving a box).
2. It generates only valid Box displacement states.
3. It limits the memory footprint by capping the priority queue to 1,000,000 safe states.
4. It uses an advanced heuristic ($h(x)$) or Weighted A* computing exact BFS distances from target zones mapped against live boxes.

## Project Structure
- `src/Modele/`: Core logical engine and AI algorithms (`IAParcoursFixe.java`).
- `src/Vue/`: Graphical swing interface.
- `src/Controleur/`: Input mediators.
- `res/Niveaux/`: Contains static text files representing puzzle topologies (e.g., Original, Minicosmos).

## Compilation & Execution
To compile the project:
```bash
javac -cp src -d out $(find src -name "*.java")
```

To run the interactive game:
```bash
java -cp "out;res" Sokoban
```

To run the AI auto-solver on a specific level (e.g., `Minicosmos`):
```bash
java -cp "out;res" SokobanAuto Minicosmos
```

## Authors
- **Lakhdar Mouhieddine**
- **Djerboa Mohamed Ilyes Amar**

Developed as an academic project focused on advanced algorithmic problem-solving and artificial intelligence.

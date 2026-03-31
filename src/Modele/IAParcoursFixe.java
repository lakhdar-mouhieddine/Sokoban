package Modele;
/*
 * Sokoban - Encore une nouvelle version (à but pédagogique) du célèbre jeu
 * Copyright (C) 2018 Guillaume Huard
 *
 * Ce programme est libre, vous pouvez le redistribuer et/ou le
 * modifier selon les termes de la Licence Publique Générale GNU publiée par la
 * Free Software Foundation (version 2 ou bien toute autre version ultérieure
 * choisie par vous).
 *
 * Ce programme est distribué car potentiellement utile, mais SANS
 * AUCUNE GARANTIE, ni explicite ni implicite, y compris les garanties de
 * commercialisation ou d'adaptation dans un but spécifique. Reportez-vous à la
 * Licence Publique Générale GNU pour plus de détails.
 *
 * Vous devez avoir reçu une copie de la Licence Publique Générale
 * GNU en même temps que ce programme ; si ce n'est pas le cas, écrivez à la Free
 * Software Foundation, Inc., 59 Temple Place, Suite 330, Boston, MA 02111-1307,
 * États-Unis.
 *
 * Contact:
 *          Guillaume.Huard@imag.fr
 *          Laboratoire LIG
 *          700 avenue centrale
 *          Domaine universitaire
 *          38401 Saint Martin d'Hères
 */

import Global.Configuration;
import Structures.Sequence;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.PriorityQueue;

class IAParcoursFixe extends IA {

	int nbLig, nbCol;
	int[] buts;
	boolean[] mort;
	int[][] distBut;

	static final int LIMITE = 1000000;
	static int[] dL = {-1, 1, 0, 0};
	static int[] dC = {0, 0, -1, 1};

	// tableaux prealloues pour les BFS (pas d'allocation dans la boucle)
	boolean[] zoneVu;    // zone du noeud courant (persiste entre les voisins)
	int[] zoneFile;
	int zoneTaille;

	boolean[] normVu;    // BFS temporaire pour normaliser les voisins
	int[] normFile;
	boolean[] tmpBox;    // marquage temporaire des caisses

	class Noeud implements Comparable<Noeud> {
		int pL, pC;
		int[] caisses;
		int g, f;
		Noeud prec;
		int direction;
		int caisseSrc;

		Noeud(int pL, int pC, int[] caisses, int g, int h, Noeud prec, int dir, int src) {
			this.pL = pL; this.pC = pC; this.caisses = caisses;
			this.g = g; this.f = g + h;
			this.prec = prec; this.direction = dir; this.caisseSrc = src;
		}
		public int compareTo(Noeud o) { return this.f - o.f; }
	}

	int[] recupButs() {
		int nb = 0;
		for (int i = 0; i < nbLig; i++)
			for (int j = 0; j < nbCol; j++)
				if (niveau.aBut(i, j)) nb++;
		int[] r = new int[nb]; int k = 0;
		for (int i = 0; i < nbLig; i++)
			for (int j = 0; j < nbCol; j++)
				if (niveau.aBut(i, j)) r[k++] = i * nbCol + j;
		return r;
	}

	int[] recupCaisses() {
		int nb = 0;
		for (int i = 0; i < nbLig; i++)
			for (int j = 0; j < nbCol; j++)
				if (niveau.aCaisse(i, j)) nb++;
		int[] r = new int[nb]; int k = 0;
		for (int i = 0; i < nbLig; i++)
			for (int j = 0; j < nbCol; j++)
				if (niveau.aCaisse(i, j)) r[k++] = i * nbCol + j;
		Arrays.sort(r);
		return r;
	}

	void marquerMorts() {
		// 1. Coins morts
		mort = new boolean[nbLig * nbCol];
		for (int i = 0; i < nbLig; i++) {
			for (int j = 0; j < nbCol; j++) {
				if (niveau.aMur(i, j) || niveau.aBut(i, j)) continue;
				boolean bH = estMurApparent(i, j-1) || estMurApparent(i, j+1);
				boolean bV = estMurApparent(i-1, j) || estMurApparent(i+1, j);
				if (bH && bV) mort[i * nbCol + j] = true;
			}
		}
		
		// 2. Lignes mortes (edges sans but bordees par un mur continu)
		boolean change = true;
		while(change) {
			change = false;
			for (int i = 0; i < nbLig; i++) {
				for (int j = 0; j < nbCol; j++) {
					if (mort[i * nbCol + j] || niveau.aMur(i, j) || niveau.aBut(i, j)) continue;
					
					// test segment horizontal
					if (estMurApparent(i-1, j) || estMurApparent(i+1, j)) {
						if (estBloqueLigne(i, j, 0, -1) && estBloqueLigne(i, j, 0, 1)) {
							mort[i * nbCol + j] = true;
							change = true;
						}
					}
					// test segment vertical
					if (estMurApparent(i, j-1) || estMurApparent(i, j+1)) {
						if (estBloqueLigne(i, j, -1, 0) && estBloqueLigne(i, j, 1, 0)) {
							mort[i * nbCol + j] = true;
							change = true;
						}
					}
				}
			}
		}
	}

	boolean estMurApparent(int l, int c) {
		return l < 0 || l >= nbLig || c < 0 || c >= nbCol || niveau.aMur(l, c);
	}

	boolean estBloqueLigne(int l, int c, int dl, int dc) {
		int cl = l + dl, cc = c + dc;
		while (cl >= 0 && cl < nbLig && cc >= 0 && cc < nbCol) {
			if (niveau.aMur(cl, cc) || mort[cl * nbCol + cc]) return true;
			if (niveau.aBut(cl, cc)) return false;
			// si on s'eloigne du mur support, on peut echapper la zone
			boolean murAdherent = (dl == 0) ? (estMurApparent(cl-1, cc) || estMurApparent(cl+1, cc)) 
											: (estMurApparent(cl, cc-1) || estMurApparent(cl, cc+1));
			if (!murAdherent) return false;
			cl += dl; cc += dc;
		}
		return true;
	}

	void calculerDistances() {
		int taille = nbLig * nbCol;
		distBut = new int[buts.length][taille];
		for (int b = 0; b < buts.length; b++) {
			Arrays.fill(distBut[b], 999999);
			int[] file = new int[taille];
			int t = 0, q = 0;
			distBut[b][buts[b]] = 0;
			file[q++] = buts[b];
			while (t < q) {
				int pos = file[t++];
				int l = pos / nbCol, c = pos % nbCol;
				for (int d = 0; d < 4; d++) {
					int nl = l + dL[d], nc = c + dC[d];
					if (nl < 0 || nl >= nbLig || nc < 0 || nc >= nbCol) continue;
					int np = nl * nbCol + nc;
					if (!niveau.aMur(nl, nc) && distBut[b][np] == 999999) {
						distBut[b][np] = distBut[b][pos] + 1;
						file[q++] = np;
					}
				}
			}
		}
	}

	boolean[] hPris; // prealloue pour matchOpt
	int hBest;       // meilleur cout trouve (pour couper)

	// matching optimal par brute-force (rapide pour n<=8)
	int matchOpt(int[] caisses, int idx, int courant) {
		if (idx == caisses.length) return courant;
		if (courant >= hBest) return courant; // couper si deja pire
		int min = 999999;
		for (int i = 0; i < buts.length; i++) {
			if (hPris[i]) continue;
			int nc = courant + distBut[i][caisses[idx]];
			if (nc >= hBest) continue; // pas la peine
			hPris[i] = true;
			int cost = matchOpt(caisses, idx + 1, nc);
			hPris[i] = false;
			if (cost < min) { min = cost; if (min < hBest) hBest = min; }
		}
		return min;
	}

	int h(int[] caisses) {
		if (caisses.length <= 8) {
			hBest = 999999;
			return matchOpt(caisses, 0, 0);
		}
		// fallback glouton pour beaucoup de caisses
		boolean[] pris = new boolean[buts.length];
		int total = 0;
		for (int c : caisses) {
			int min = 999999; int best = 0;
			for (int i = 0; i < buts.length; i++) {
				if (pris[i]) continue;
				if (distBut[i][c] < min) { min = distBut[i][c]; best = i; }
			}
			pris[best] = true;
			total += min;
		}
		return total;
	}

	// detecte les blocs 2x2 (caisse/mur) dont au moins une caisse n'est pas un but
	boolean deadlock2x2(int dest, int[] nc) {
		int l = dest / nbCol, c = dest % nbCol;
		for (int dl = -1; dl <= 0; dl++) {
			for (int dc = -1; dc <= 0; dc++) {
				int l1 = l+dl, c1 = c+dc, l2 = l1+1, c2 = c1+1;
				if (l1 < 0 || l2 >= nbLig || c1 < 0 || c2 >= nbCol) continue;
				if (bloque(l1,c1,nc) && bloque(l1,c2,nc) && bloque(l2,c1,nc) && bloque(l2,c2,nc)) {
					boolean dead = false;
					if (caisseSeule(l1, c1, nc) && !niveau.aBut(l1, c1)) dead = true;
					if (caisseSeule(l1, c2, nc) && !niveau.aBut(l1, c2)) dead = true;
					if (caisseSeule(l2, c1, nc) && !niveau.aBut(l2, c1)) dead = true;
					if (caisseSeule(l2, c2, nc) && !niveau.aBut(l2, c2)) dead = true;
					if (dead) return true;
				}
			}
		}
		return false;
	}

	boolean bloque(int l, int c, int[] nc) {
		if (niveau.aMur(l, c)) return true;
		return Arrays.binarySearch(nc, l * nbCol + c) >= 0;
	}

	boolean caisseSeule(int l, int c, int[] nc) {
		return Arrays.binarySearch(nc, l * nbCol + c) >= 0;
	}

	// BFS zone du noeud courant. Retourne la pos canonique (min).
	// Le resultat reste dans zoneVu pour verifier l'accessibilite apres.
	int bfsZone(int pl, int pc, int[] caisses) {
		// nettoyer la zone precedente
		for (int i = 0; i < zoneTaille; i++) zoneVu[zoneFile[i]] = false;

		for (int c : caisses) tmpBox[c] = true;

		int t = 0, q = 0;
		int start = pl * nbCol + pc;
		zoneVu[start] = true;
		zoneFile[q++] = start;
		int minPos = start;

		while (t < q) {
			int pos = zoneFile[t++];
			int l = pos / nbCol, c = pos % nbCol;
			for (int d = 0; d < 4; d++) {
				int nl = l + dL[d], nc = c + dC[d];
				if (nl < 0 || nl >= nbLig || nc < 0 || nc >= nbCol) continue;
				int np = nl * nbCol + nc;
				if (!zoneVu[np] && !niveau.aMur(nl, nc) && !tmpBox[np]) {
					zoneVu[np] = true;
					zoneFile[q++] = np;
					if (np < minPos) minPos = np;
				}
			}
		}

		for (int c : caisses) tmpBox[c] = false;
		zoneTaille = q;
		return minPos;
	}

	// BFS rapide juste pour trouver la pos canonique d'un voisin
	// On nettoie tout apres (pas besoin de garder la zone)
	int normVoisin(int pl, int pc, int[] caisses) {
		for (int c : caisses) tmpBox[c] = true;

		int t = 0, q = 0;
		int start = pl * nbCol + pc;
		normVu[start] = true;
		normFile[q++] = start;
		int minPos = start;

		while (t < q) {
			int pos = normFile[t++];
			int l = pos / nbCol, c = pos % nbCol;
			for (int d = 0; d < 4; d++) {
				int nl = l + dL[d], nc = c + dC[d];
				if (nl < 0 || nl >= nbLig || nc < 0 || nc >= nbCol) continue;
				int np = nl * nbCol + nc;
				if (!normVu[np] && !niveau.aMur(nl, nc) && !tmpBox[np]) {
					normVu[np] = true;
					normFile[q++] = np;
					if (np < minPos) minPos = np;
				}
			}
		}

		// nettoyage rapide (on touche que ce qu'on a visite)
		for (int i = 0; i < q; i++) normVu[normFile[i]] = false;
		for (int c : caisses) tmpBox[c] = false;
		return minPos;
	}

	class Etat {
		int canon;
		int[] caisses;
		int hash;
		Etat(int canon, int[] caisses) {
			this.canon = canon;
			this.caisses = caisses;
			int h = canon;
			for (int c : caisses) h = h * 31 + c;
			this.hash = h;
		}
		@Override
		public int hashCode() { return hash; }
		@Override
		public boolean equals(Object o) {
			Etat e = (Etat) o;
			if (canon != e.canon) return false;
			return Arrays.equals(caisses, e.caisses);
		}
	}

	boolean toutesSurBut(int[] caisses) {
		for (int c : caisses)
			if (!niveau.aBut(c / nbCol, c % nbCol)) return false;
		return true;
	}

	LinkedList<int[]> trouverChemin(Niveau niv, int bl, int bc) {
		int pl = niv.lignePousseur(), pc = niv.colonnePousseur();
		if (pl == bl && pc == bc) return new LinkedList<>();
		int sz = niv.lignes() * niv.colonnes();
		int[] par = new int[sz]; int[] dir = new int[sz];
		Arrays.fill(par, -1);
		int[] file = new int[sz]; int t = 0, q = 0;
		int dep = pl * niv.colonnes() + pc;
		int arr = bl * niv.colonnes() + bc;
		par[dep] = dep; file[q++] = dep;
		while (t < q) {
			int pos = file[t++];
			if (pos == arr) break;
			int l = pos / niv.colonnes(), c = pos % niv.colonnes();
			for (int d = 0; d < 4; d++) {
				int nl = l + dL[d], nc = c + dC[d];
				if (nl < 0 || nl >= niv.lignes() || nc < 0 || nc >= niv.colonnes()) continue;
				int np = nl * niv.colonnes() + nc;
				if (par[np] == -1 && !niv.aMur(nl, nc) && !niv.aCaisse(nl, nc)) {
					par[np] = pos; dir[np] = d; file[q++] = np;
				}
			}
		}
		if (par[arr] == -1) return null;
		LinkedList<int[]> res = new LinkedList<>();
		int pos = arr;
		while (pos != dep) { res.addFirst(new int[]{dL[dir[pos]], dC[dir[pos]]}); pos = par[pos]; }
		return res;
	}

	@Override
	public Sequence<Coup> joue() {
		Sequence<Coup> resultat = Configuration.nouvelleSequence();
		if (niveau.estTermine()) return resultat;

		nbLig = niveau.lignes(); nbCol = niveau.colonnes();
		buts = recupButs();
		marquerMorts();
		calculerDistances();
		hPris = new boolean[buts.length];

		// init des tableaux BFS (une seule fois)
		int sz = nbLig * nbCol;
		zoneVu = new boolean[sz]; zoneFile = new int[sz]; zoneTaille = 0;
		normVu = new boolean[sz]; normFile = new int[sz];
		tmpBox = new boolean[sz];

		int[] caisses0 = recupCaisses();
		int pl0 = niveau.lignePousseur(), pc0 = niveau.colonnePousseur();

		PriorityQueue<Noeud> open = new PriorityQueue<>();
		HashMap<Etat, Integer> bestG = new HashMap<>();

		int c0 = bfsZone(pl0, pc0, caisses0);
		bestG.put(new Etat(c0, caisses0), 0);
		open.add(new Noeud(pl0, pc0, caisses0, 0, h(caisses0), null, -1, -1));

		Noeud sol = null;

		while (!open.isEmpty() && bestG.size() < LIMITE) {
			Noeud cur = open.poll();
			if (toutesSurBut(cur.caisses)) { sol = cur; break; }

			int cc = bfsZone(cur.pL, cur.pC, cur.caisses);
			Etat etatC = new Etat(cc, cur.caisses);
			Integer bg = bestG.get(etatC);
			if (bg != null && bg < cur.g) continue;

			for (int posCaisse : cur.caisses) {
				int cl = posCaisse / nbCol, ccc = posCaisse % nbCol;
				for (int d = 0; d < 4; d++) {
					int rl = cl - dL[d], rc = ccc - dC[d];
					if (rl < 0 || rl >= nbLig || rc < 0 || rc >= nbCol) continue;
					if (niveau.aMur(rl, rc) || !zoneVu[rl * nbCol + rc]) continue;

					int dl = cl + dL[d], dc = ccc + dC[d];
					if (dl < 0 || dl >= nbLig || dc < 0 || dc >= nbCol) continue;
					int dest = dl * nbCol + dc;
					if (niveau.aMur(dl, dc)) continue;
					if (Arrays.binarySearch(cur.caisses, dest) >= 0) continue;
					if (mort[dest]) continue;

					int[] nc = cur.caisses.clone();
					for (int i = 0; i < nc.length; i++)
						if (nc[i] == posCaisse) { nc[i] = dest; break; }
					Arrays.sort(nc);

					// deadlock 2x2
					if (deadlock2x2(dest, nc)) continue;

					int ng = cur.g + 1;
					int ncan = normVoisin(cl, ccc, nc);
					Etat nk = new Etat(ncan, nc);
					Integer old = bestG.get(nk);
					if (old != null && old <= ng) continue;
					bestG.put(nk, ng);

					// Weighted A* : multiplicateur 1.2 pour un parcours très agressif 
					// Privilégie la profondeur au détriment de l'optimalité parfaite pour éviter le TIMEOUT
					open.add(new Noeud(cl, ccc, nc, ng, (int)(h(nc) * 1.2), cur, d, posCaisse));
				}
			}
		}

		if (sol == null) return resultat;

		LinkedList<Noeud> chemin = new LinkedList<>();
		Noeud n = sol;
		while (n.prec != null) { chemin.addFirst(n); n = n.prec; }

		Niveau copie = niveau.clone();
		for (Noeud etape : chemin) {
			int cl = etape.caisseSrc / nbCol, ccc = etape.caisseSrc % nbCol;
			int rl = cl - dL[etape.direction], rc = ccc - dC[etape.direction];
			LinkedList<int[]> dep = trouverChemin(copie, rl, rc);
			if (dep != null) {
				for (int[] pas : dep) {
					Coup cp = copie.elaboreCoup(pas[0], pas[1]);
					if (cp != null) { copie.joue(cp); resultat.insereQueue(cp); }
				}
			}
			Coup cp = copie.elaboreCoup(dL[etape.direction], dC[etape.direction]);
			if (cp != null) { copie.joue(cp); resultat.insereQueue(cp); }
		}
		return resultat;
	}
}
